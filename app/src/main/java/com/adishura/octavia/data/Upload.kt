package com.adishura.octavia.data

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import android.util.Base64OutputStream
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody
import okio.BufferedSink
import java.io.FilterOutputStream
import java.io.IOException

/** GitHub's web upload limit; also keeps uploads quick and reliable on mobile data. */
const val MAX_UPLOAD_BYTES = 25L * 1024 * 1024

/** Release attachments can be much larger; GitHub allows up to 2 GB. */
const val MAX_ASSET_BYTES = 1024L * 1024 * 1024

/** "https://uploads.github.com/…/assets{?name,label}" → upload URL for [fileName]. */
fun assetUploadUrl(template: String, fileName: String): String =
    template.substringBefore('{') + "?name=" + java.net.URLEncoder.encode(fileName, "UTF-8").replace("+", "%20")

/** Release tags can't contain spaces or a few special characters. Pure, so it is unit-tested. */
fun tagProblem(tag: String): String? = when {
    tag.isBlank() -> "Enter a tag, for example RC-VII"
    tag.any { it.isWhitespace() } -> "Tags can't contain spaces"
    tag.any { it in "~^:?*[\\" } || tag.contains("..") || tag.endsWith(".") || tag.startsWith("-") ->
        "Tags can't contain ~ ^ : ? * [ \\ or .."
    else -> null
}

data class LocalFile(val uri: Uri, val name: String, val size: Long)

/** Reads the display name and size of a shared, picked or dropped file. */
fun ContentResolver.describe(uri: Uri): LocalFile {
    var name: String? = null
    var size = -1L
    runCatching {
        query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val n = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val s = c.getColumnIndex(OpenableColumns.SIZE)
                if (n >= 0 && !c.isNull(n)) name = c.getString(n)
                if (s >= 0 && !c.isNull(s)) size = c.getLong(s)
            }
        }
    }
    return LocalFile(uri, safeFileName(name ?: uri.lastPathSegment ?: "file"), size)
}

/** Strips characters GitHub paths can't hold. Pure, so it is unit-tested. */
fun safeFileName(raw: String): String {
    val cleaned = raw.substringAfterLast('/').substringAfterLast('\\')
        .replace(Regex("[\\u0000-\\u001F:*?\"<>|]"), "_")
        .trim()
    return if (cleaned.isEmpty() || cleaned == "." || cleaned == "..") "file" else cleaned
}

/** Joins a folder path and a file name into a repo path. */
fun repoPath(dir: String, name: String): String =
    if (dir.isBlank()) name else dir.trim('/') + "/" + name

/**
 * Request body for GitHub's "create or update file" call that streams the file as base64
 * straight from disk, so even a 25 MB file never sits in memory in one piece.
 * It can be written more than once (OkHttp may retry), reopening the file each time.
 */
class StreamingUploadBody(
    private val resolver: ContentResolver,
    private val uri: Uri,
    private val totalBytes: Long,
    private val message: String,
    private val branch: String,
    private val sha: String?,
    private val onProgress: (Float) -> Unit,
) : RequestBody() {
    override fun contentType(): MediaType = "application/json".toMediaType()
    override fun contentLength(): Long = -1

    override fun writeTo(sink: BufferedSink) {
        sink.writeUtf8("{\"message\":")
        sink.writeUtf8(JsonPrimitive(message).toString())
        sink.writeUtf8(",\"branch\":")
        sink.writeUtf8(JsonPrimitive(branch).toString())
        if (sha != null) {
            sink.writeUtf8(",\"sha\":")
            sink.writeUtf8(JsonPrimitive(sha).toString())
        }
        sink.writeUtf8(",\"content\":\"")
        sink.flush()

        val input = resolver.openInputStream(uri) ?: throw IOException("Couldn't open the file")
        input.use { ins ->
            // Base64OutputStream would close the sink when closed; shield it.
            val shield = object : FilterOutputStream(sink.outputStream()) {
                override fun close() = flush()
            }
            val b64 = Base64OutputStream(shield, Base64.NO_WRAP)
            val buf = ByteArray(64 * 1024)
            var sent = 0L
            while (true) {
                val n = ins.read(buf)
                if (n < 0) break
                sent += n
                if (sent > MAX_UPLOAD_BYTES) throw IOException("File is larger than 25 MB")
                b64.write(buf, 0, n)
                if (totalBytes > 0) onProgress((sent.toFloat() / totalBytes).coerceAtMost(1f))
            }
            b64.close()
        }
        sink.writeUtf8("\"}")
    }
}

/** Streams a file's raw bytes for a release asset upload, reporting progress. */
class StreamingRawBody(
    private val open: () -> java.io.InputStream,
    private val length: Long,
    private val type: String,
    private val onProgress: (Float) -> Unit,
) : RequestBody() {
    override fun contentType(): MediaType = type.toMediaType()
    override fun contentLength(): Long = length

    override fun writeTo(sink: BufferedSink) {
        open().use { ins ->
            val buf = ByteArray(64 * 1024)
            var sent = 0L
            while (true) {
                val n = ins.read(buf)
                if (n < 0) break
                sink.write(buf, 0, n)
                sent += n
                if (length > 0) onProgress((sent.toFloat() / length).coerceAtMost(1f))
            }
        }
    }
}
