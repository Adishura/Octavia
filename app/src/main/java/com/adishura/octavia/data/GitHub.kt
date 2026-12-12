package com.adishura.octavia.data

import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.Cache
import okhttp3.CacheControl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * GitHub REST + GraphQL client.
 *
 * - Every GET is revalidated with GitHub using the saved ETag. Unchanged pages come back as
 *   304, which load instantly and don't count against the hourly limit.
 * - With no network, saved pages are shown and [offline] turns true.
 * - A 401 calls [onUnauthorized] so the app can return to sign-in.
 */
class GitHub(
    private val token: String,
    cacheDir: File? = null,
    private val onUnauthorized: () -> Unit = {},
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .apply { if (cacheDir != null) cache(sharedCache(cacheDir)) }
        .build()

    // Uploads can take a while for GitHub to process: give them longer.
    private val slowClient = client.newBuilder()
        .writeTimeout(300, TimeUnit.SECONDS)
        .readTimeout(300, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
        .build()

    private val base = "https://api.github.com"
    private val jsonType = "application/json".toMediaType()
    private val _offline = MutableStateFlow(false)
    val offline: StateFlow<Boolean> = _offline

    val json = Json { ignoreUnknownKeys = true; coerceInputValues = true; explicitNulls = false }

    private fun request(url: String, method: String, accept: String, body: RequestBody?, cache: CacheControl?) =
        Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $token")
            .header("Accept", accept)
            .header("X-GitHub-Api-Version", "2022-11-28")
            .header("User-Agent", "Octavia-Android")
            .apply { if (cache != null) cacheControl(cache) }
            .method(method, body ?: if (method in setOf("PUT", "PATCH")) ByteArray(0).toRequestBody() else null)
            .build()

    private suspend fun call(
        path: String,
        method: String = "GET",
        accept: String = "application/vnd.github+json",
        body: RequestBody? = null,
        allow404: Boolean = false,
        slow: Boolean = false,
    ): Pair<Int, String> = withContext(Dispatchers.IO) {
        val url = if (path.startsWith("http")) path else base + path
        val isGet = method == "GET"
        val response: Response = try {
            (if (slow) slowClient else client).newCall(request(url, method, accept, body, if (isGet) NO_CACHE else null))
                .execute()
                .also { _offline.value = false }
        } catch (e: IOException) {
            if (!isGet) throw e
            // No network: fall back to the saved copy, if there is one.
            val cached = client.newCall(request(url, method, accept, null, CacheControl.FORCE_CACHE)).execute()
            if (cached.code == 504) { cached.close(); throw OfflineException() }
            _offline.value = true
            cached
        }
        response.use { res ->
            val text = res.body?.string().orEmpty()
            if (!res.isSuccessful && !(allow404 && res.code == 404)) {
                val apiMsg = runCatching {
                    json.parseToJsonElement(text).jsonObject["message"]?.jsonPrimitive?.content
                }.getOrNull()
                if (res.code == 401) onUnauthorized()
                throw GitHubException(
                    res.code,
                    httpErrorMessage(
                        res.code, apiMsg,
                        res.header("x-ratelimit-remaining"),
                        res.header("x-ratelimit-reset"),
                        res.header("retry-after"),
                    ),
                )
            }
            res.code to text
        }
    }

    private suspend inline fun <reified T> get(path: String): T =
        json.decodeFromString(call(path).second)

    private fun enc(s: String) = Uri.encode(s)
    private fun encPath(p: String) = p.split('/').joinToString("/") { Uri.encode(it) }

    // ---- Users ----
    suspend fun me(): User = get("/user")
    suspend fun user(login: String): User = get("/users/${enc(login)}")

    // ---- Repos (paged, 1-based) ----
    /** [visibility] is all, public or private. */
    suspend fun myRepos(page: Int, visibility: String = "all"): List<Repo> =
        get("/user/repos?sort=updated&visibility=$visibility&per_page=$PER_PAGE&page=$page")

    suspend fun userRepos(login: String, page: Int): List<Repo> =
        get("/users/${enc(login)}/repos?sort=updated&per_page=$PER_PAGE&page=$page")

    suspend fun starred(page: Int): List<Repo> = get("/user/starred?per_page=$PER_PAGE&page=$page")

    suspend fun repo(owner: String, name: String): Repo = get("/repos/${enc(owner)}/${enc(name)}")

    suspend fun contents(owner: String, name: String, path: String): List<ContentItem> {
        val (code, body) = call(
            "/repos/${enc(owner)}/${enc(name)}/contents/${encPath(path)}",
            allow404 = path.isBlank(),
        )
        // A brand-new repository with no commits answers 404 for its root: show it as empty.
        if (code == 404) return emptyList()
        val items: List<ContentItem> = json.decodeFromString(body)
        return items.sortedWith(compareBy({ it.type != "dir" }, { it.name.lowercase() }))
    }

    /** README rendered to HTML by GitHub; null when the repo has none. */
    suspend fun readmeHtml(owner: String, name: String): String? {
        val (code, body) = call(
            "/repos/${enc(owner)}/${enc(name)}/readme",
            accept = "application/vnd.github.html+json",
            allow404 = true,
        )
        return if (code == 404) null else body
    }

    suspend fun rawFile(owner: String, name: String, path: String): String =
        call(
            "/repos/${enc(owner)}/${enc(name)}/contents/${encPath(path)}",
            accept = "application/vnd.github.raw+json",
        ).second

    suspend fun renderMarkdown(text: String, context: String): String {
        val body = buildJsonObject {
            put("text", text); put("mode", "gfm"); put("context", context)
        }.toString().toRequestBody(jsonType)
        return call("/markdown", method = "POST", accept = "text/html", body = body).second
    }

    // ---- Upload ----
    /** What is at [path] now: null if nothing, else (type, sha). */
    suspend fun pathInfo(owner: String, name: String, branch: String, path: String): Pair<String, String>? {
        val (code, body) = call(
            "/repos/${enc(owner)}/${enc(name)}/contents/${encPath(path)}?ref=${enc(branch)}",
            allow404 = true,
        )
        if (code == 404) return null
        val el = json.parseToJsonElement(body)
        if (el !is kotlinx.serialization.json.JsonObject) return "dir" to ""
        val type = el["type"]?.jsonPrimitive?.content ?: "file"
        return type to (el["sha"]?.jsonPrimitive?.content ?: "")
    }

    /** Creates or replaces one file as a single commit. Pass [sha] to replace an existing file. */
    suspend fun uploadFile(
        resolver: android.content.ContentResolver,
        file: LocalFile,
        owner: String,
        name: String,
        branch: String,
        path: String,
        message: String,
        sha: String?,
        onProgress: (Float) -> Unit,
    ) {
        val body = StreamingUploadBody(resolver, file.uri, file.size, message, branch, sha, onProgress)
        call("/repos/${enc(owner)}/${enc(name)}/contents/${encPath(path)}", method = "PUT", body = body, slow = true)
    }

    // ---- Releases ----
    suspend fun releases(owner: String, name: String, page: Int): List<Release> =
        get("/repos/${enc(owner)}/${enc(name)}/releases?per_page=$PER_PAGE&page=$page")

    /** Id of the release GitHub marks as Latest, or null. */
    suspend fun latestReleaseId(owner: String, name: String): Long? {
        val (code, body) = call("/repos/${enc(owner)}/${enc(name)}/releases/latest", allow404 = true)
        if (code == 404) return null
        return json.decodeFromString<Release>(body).id
    }

    suspend fun release(owner: String, name: String, id: Long): Release =
        get("/repos/${enc(owner)}/${enc(name)}/releases/$id")

    private fun releaseJson(tag: String, target: String, title: String, notes: String, draft: Boolean, prerelease: Boolean) =
        buildJsonObject {
            put("tag_name", tag); put("target_commitish", target); put("name", title)
            put("body", notes); put("draft", draft); put("prerelease", prerelease)
        }.toString().toRequestBody(jsonType)

    suspend fun createRelease(owner: String, name: String, tag: String, target: String, title: String, notes: String, draft: Boolean, prerelease: Boolean): Release =
        json.decodeFromString(
            call("/repos/${enc(owner)}/${enc(name)}/releases", method = "POST",
                body = releaseJson(tag, target, title, notes, draft, prerelease)).second,
        )

    suspend fun updateRelease(owner: String, name: String, id: Long, tag: String, target: String, title: String, notes: String, draft: Boolean, prerelease: Boolean): Release =
        json.decodeFromString(
            call("/repos/${enc(owner)}/${enc(name)}/releases/$id", method = "PATCH",
                body = releaseJson(tag, target, title, notes, draft, prerelease)).second,
        )

    suspend fun deleteRelease(owner: String, name: String, id: Long) {
        call("/repos/${enc(owner)}/${enc(name)}/releases/$id", method = "DELETE")
    }

    suspend fun deleteAsset(owner: String, name: String, assetId: Long, ignoreMissing: Boolean = false) {
        call("/repos/${enc(owner)}/${enc(name)}/releases/assets/$assetId", method = "DELETE", allow404 = ignoreMissing)
    }

    suspend fun uploadAsset(uploadUrlTemplate: String, fileName: String, body: RequestBody): Asset =
        json.decodeFromString(
            call(assetUploadUrl(uploadUrlTemplate, fileName), method = "POST", body = body, slow = true).second,
        )

    suspend fun renameAsset(owner: String, name: String, assetId: Long, newName: String) {
        val body = buildJsonObject { put("name", newName) }.toString().toRequestBody(jsonType)
        call("/repos/${enc(owner)}/${enc(name)}/releases/assets/$assetId", method = "PATCH", body = body)
    }

    // ---- Stars ----
    suspend fun isStarred(owner: String, name: String): Boolean =
        call("/user/starred/${enc(owner)}/${enc(name)}", allow404 = true).first == 204

    suspend fun setStarred(owner: String, name: String, star: Boolean) {
        call("/user/starred/${enc(owner)}/${enc(name)}", method = if (star) "PUT" else "DELETE")
    }

    // ---- Notifications ----
    suspend fun notifications(all: Boolean, page: Int): List<Notification> =
        get("/notifications?all=$all&per_page=$PER_PAGE&page=$page")

    suspend fun markAllRead() {
        call("/notifications", method = "PUT", body = "{}".toRequestBody(jsonType))
    }

    suspend fun markRead(id: String) {
        call("/notifications/threads/${enc(id)}", method = "PATCH")
    }

    // ---- Search (GitHub returns at most 1,000 results) ----
    suspend fun searchRepos(q: String, page: Int): List<Repo> =
        get<SearchResult<Repo>>("/search/repositories?q=${enc(q)}&per_page=$PER_PAGE&page=$page").items

    suspend fun searchUsers(q: String, page: Int): List<Owner> =
        get<SearchResult<Owner>>("/search/users?q=${enc(q)}&per_page=$PER_PAGE&page=$page").items

    // ---- Contribution chart (GraphQL) ----
    suspend fun contributions(login: String): ContributionCalendar {
        val query = """
            query(${'$'}login: String!) {
              user(login: ${'$'}login) {
                contributionsCollection {
                  contributionCalendar {
                    totalContributions
                    weeks { contributionDays { contributionCount date weekday } }
                  }
                }
              }
            }
        """.trimIndent()
        val body = buildJsonObject {
            put("query", query)
            putJsonObject("variables") { put("login", login) }
        }.toString().toRequestBody(jsonType)
        return parseContributions(json, call("/graphql", method = "POST", body = body).second)
    }

    companion object {
        private val NO_CACHE: CacheControl = CacheControl.Builder().noCache().build()
        private const val CACHE_BYTES = 30L * 1024 * 1024

        // OkHttp allows only one Cache per folder, so every client (one per sign-in) shares it.
        @Volatile private var cache: Cache? = null

        private fun sharedCache(cacheDir: File): Cache =
            cache ?: synchronized(this) { cache ?: Cache(File(cacheDir, "http"), CACHE_BYTES).also { cache = it } }

        /** Forgets every saved page, so the next account never sees the last one's data offline. */
        fun clearCache() {
            runCatching { cache?.evictAll() }
        }
    }
}

/** Parses the GraphQL contribution reply. Kept separate so it can be unit-tested. */
fun parseContributions(json: Json, text: String): ContributionCalendar {
    val root = json.parseToJsonElement(text).jsonObject
    root["errors"]?.let { errs ->
        val msg = errs.jsonArray.firstOrNull()?.jsonObject?.get("message")?.jsonPrimitive?.content
        throw GitHubException(200, msg ?: "GraphQL error")
    }
    val cal = root["data"]?.jsonObject?.get("user")?.jsonObject
        ?.get("contributionsCollection")?.jsonObject
        ?.get("contributionCalendar")?.jsonObject
        ?: throw GitHubException(200, "No contribution data")
    val weeks = cal["weeks"]?.jsonArray.orEmpty().map { w ->
        w.jsonObject["contributionDays"]?.jsonArray.orEmpty().map { d ->
            val o = d.jsonObject
            ContributionDay(
                date = o["date"]!!.jsonPrimitive.content,
                count = o["contributionCount"]!!.jsonPrimitive.int,
                weekday = o["weekday"]!!.jsonPrimitive.int.coerceIn(0, 6),
            )
        }
    }
    return ContributionCalendar(cal["totalContributions"]?.jsonPrimitive?.int ?: 0, weeks)
}
