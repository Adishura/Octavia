package com.adishura.octavia.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.adishura.octavia.R
import com.adishura.octavia.data.Asset
import com.adishura.octavia.data.MAX_IMPORTED_TITLE
import com.adishura.octavia.data.MAX_NOTES
import com.adishura.octavia.data.MAX_REF
import com.adishura.octavia.data.MAX_TITLE
import com.adishura.octavia.data.Release
import com.adishura.octavia.data.friendly
import com.adishura.octavia.data.tagProblem
import com.adishura.octavia.ui.components.EmptyView
import com.adishura.octavia.ui.components.HtmlView
import com.adishura.octavia.ui.components.Load
import com.adishura.octavia.ui.components.LoadView
import com.adishura.octavia.ui.components.LocalGitHub
import com.adishura.octavia.ui.components.Pager
import com.adishura.octavia.ui.components.PageState
import com.adishura.octavia.ui.components.PullRefreshBox
import com.adishura.octavia.ui.components.Tag
import com.adishura.octavia.ui.components.ago
import com.adishura.octavia.ui.components.keepingLast
import com.adishura.octavia.ui.components.openUrl
import com.adishura.octavia.ui.components.pagedItems
import com.adishura.octavia.ui.components.rememberLoad
import com.adishura.octavia.ui.components.rememberPullState
import com.adishura.octavia.ui.upload.Phase
import com.adishura.octavia.ui.upload.Target
import com.adishura.octavia.ui.upload.UploadSheet
import com.adishura.octavia.ui.upload.UploadViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Bumped after any release change so every release list reloads. */
object ReleaseEvents {
    val version = MutableStateFlow(0)
    fun changed() { version.value++ }
}

// ---------------------------------------------------------------- list (tab on repo page)

fun LazyListScope.releaseItems(
    state: PageState<Release>,
    pager: Pager<Release>,
    latestId: Long?,
    onOpen: (Release) -> Unit,
) = pagedItems(state, pager, { it.id }, "No releases yet") { r -> ReleaseCard(r, r.id == latestId) { onOpen(r) } }

@Composable
private fun ReleaseCard(r: Release, latest: Boolean, onClick: () -> Unit) {
    ElevatedCard(onClick = onClick, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(r.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                Badges(r, latest)
            }
            Spacer(Modifier.size(4.dp))
            Text(
                listOfNotNull(
                    r.tag,
                    (r.publishedAt ?: r.createdAt)?.let { (if (r.draft) "created " else "") + ago(it) },
                    "${r.assets.size} ${if (r.assets.size == 1) "file" else "files"}",
                ).joinToString("  ·  "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun Badges(r: Release, latest: Boolean) {
    if (r.draft) Tag("Draft")
    if (r.prerelease) Tag("Pre-release")
    if (latest && !r.draft) Tag("Latest")
}

// ---------------------------------------------------------------- release page

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReleaseScreen(owner: String, name: String, id: Long, onBack: () -> Unit, onEdit: (Long) -> Unit) {
    val gh = LocalGitHub.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val version by ReleaseEvents.version.collectAsState()
    var reload by rememberSaveable { mutableIntStateOf(0) }
    val (release, busy) = rememberLoad("release", owner, name, id, version, reload) { gh.release(owner, name, id) }.keepingLast()
    val repo = rememberLoad("repo", owner, name) { gh.repo(owner, name) }
    val canWrite = (repo as? Load.Done)?.value?.permissions?.push == true
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var menu by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var working by remember { mutableStateOf(false) }
    var deleteAsset by remember { mutableStateOf<Asset?>(null) }
    val pull = rememberPullState()

    val uploads: UploadViewModel = viewModel()
    val uploadState by uploads.state.collectAsState()
    val uploaded by uploads.uploadedCount.collectAsState()
    LaunchedEffect(uploaded) { if (uploaded > 0) reload++ }
    val r = (release as? Load.Done)?.value
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty() && r != null) {
            uploads.prepare(
                gh, context.contentResolver,
                Target.ReleaseAssets(owner, name, r.title, r.uploadUrl, r.assets.associate { it.name to it.id }),
                uris,
            )
        }
    }

    fun act(block: suspend () -> Unit, after: () -> Unit = {}) {
        working = true
        scope.launch {
            try {
                block(); ReleaseEvents.changed(); after()
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                error = friendly(e)
            } finally {
                working = false
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(r?.title ?: "Release", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                actions = {
                    if (canWrite && r != null) IconButton(onClick = { onEdit(id) }) { Icon(Icons.Filled.Edit, "Edit") }
                    IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "More") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        if (canWrite && r?.draft == true) DropdownMenuItem(text = { Text("Publish") }, onClick = { menu = false; confirm = "publish" })
                        DropdownMenuItem(text = { Text("Open on GitHub") }, onClick = {
                            menu = false; r?.let { openUrl(context, it.htmlUrl) }
                        })
                        if (canWrite && r != null) DropdownMenuItem(text = { Text("Delete release") }, onClick = { menu = false; confirm = "delete" })
                    }
                },
            )
        },
    ) { pad ->
        PullRefreshBox(refreshing = busy || working, onRefresh = { reload++ }, state = pull, modifier = Modifier.fillMaxSize().padding(pad)) {
            LoadView(release, { reload++ }) { rel ->
                Column(Modifier.fillMaxSize()) {
                    Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { Badges(rel, false) }
                        Spacer(Modifier.size(6.dp))
                        Text(
                            listOfNotNull(
                                "Tag ${rel.tag}",
                                rel.target.takeIf { it.isNotBlank() }?.let { "on $it" },
                                rel.author?.login?.let { "by $it" },
                                (rel.publishedAt ?: rel.createdAt)?.let { ago(it) },
                            ).joinToString("  ·  "),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    PrimaryTabRow(selectedTabIndex = tab) {
                        Tab(tab == 0, { tab = 0 }, text = { Text("Notes") })
                        Tab(tab == 1, { tab = 1 }, text = { Text("Files (${rel.assets.size})") })
                    }
                    if (tab == 0) {
                        val body = rel.body.orEmpty()
                        if (body.isBlank()) {
                            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) { EmptyView("No release notes") }
                        } else {
                            val html = rememberLoad("notes", owner, name, body) { gh.renderMarkdown(body, "$owner/$name") }
                            LoadView(html) {
                                HtmlView(it, "https://github.com/$owner/$name/", Modifier.fillMaxSize(), pull)
                            }
                        }
                    } else {
                        if (rel.assets.isEmpty()) {
                            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                                EmptyView(if (canWrite) "No files yet. Tap Attach files to add your APK." else "No files")
                            }
                        } else LazyColumn(Modifier.fillMaxSize()) {
                            items(rel.assets, key = { it.id }) { a -> AssetRow(a, canWrite, { openUrl(context, a.downloadUrl) }) { deleteAsset = a } }
                            item { Spacer(Modifier.size(88.dp)) }
                        }
                    }
                }
            }
            if (tab == 1 && canWrite && r != null && uploadState.phase == Phase.Hidden) {
                ExtendedFloatingActionButton(
                    onClick = { picker.launch(arrayOf("*/*")) },
                    icon = { Icon(painterResource(R.drawable.ic_upload), null) },
                    text = { Text("Attach files") },
                    modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
                )
            }
        }
    }

    UploadSheet(uploads, onUpload = { uploads.start(gh, context.contentResolver) }, onRetry = { uploads.retryFailed(gh, context.contentResolver) })

    val rel = r
    when {
        confirm == "publish" && rel != null -> AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text("Publish ${rel.title}?") },
            text = { Text("This creates the tag ${rel.tag} on ${rel.target.ifBlank { "the default branch" }} and makes the release visible to everyone who can see this repository.") },
            confirmButton = {
                TextButton(onClick = {
                    confirm = null
                    act({ gh.updateRelease(owner, name, id, rel.tag, rel.target, rel.name.orEmpty(), rel.body.orEmpty(), draft = false, prerelease = rel.prerelease) }) { reload++ }
                }) { Text("Publish") }
            },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Cancel") } },
        )
        confirm == "delete" && rel != null -> AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text("Delete ${rel.title}?") },
            text = { Text("The release and its ${rel.assets.size} files are deleted. The tag ${rel.tag} stays in the repository.") },
            confirmButton = {
                TextButton(onClick = {
                    confirm = null
                    act({ gh.deleteRelease(owner, name, id) }) { onBack() }
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Cancel") } },
        )
    }
    deleteAsset?.let { a ->
        AlertDialog(
            onDismissRequest = { deleteAsset = null },
            title = { Text("Delete ${a.name}?") },
            text = { Text("This file is removed from the release.") },
            confirmButton = {
                TextButton(onClick = {
                    deleteAsset = null
                    act({ gh.deleteAsset(owner, name, a.id) }) { reload++ }
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { deleteAsset = null }) { Text("Cancel") } },
        )
    }
    error?.let { msg ->
        AlertDialog(
            onDismissRequest = { error = null },
            title = { Text("That didn't work") },
            text = { Text(msg) },
            confirmButton = { TextButton(onClick = { error = null }) { Text("OK") } },
        )
    }
}

@Composable
private fun AssetRow(a: Asset, canDelete: Boolean, onOpen: () -> Unit, onDelete: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onOpen).padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(R.drawable.ic_file), null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(a.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                "${size(a.size)}  ·  ${a.downloads} ${if (a.downloads == 1) "download" else "downloads"}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            a.digest?.removePrefix("sha256:")?.let {
                Text(
                    "SHA-256  $it",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.outline,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (canDelete) IconButton(onClick = onDelete) { Icon(Icons.Filled.Delete, "Delete ${a.name}", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
    HorizontalDivider(Modifier.padding(start = 56.dp))
}

// ---------------------------------------------------------------- draft editor

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReleaseEditScreen(
    owner: String,
    name: String,
    id: Long?,
    onBack: () -> Unit,
    onSaved: (id: Long, created: Boolean) -> Unit,
) {
    val gh = LocalGitHub.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = rememberLoad("repo", owner, name) { gh.repo(owner, name) }
    val existing = if (id != null) rememberLoad("release", owner, name, id) { gh.release(owner, name, id) } else null

    var filled by rememberSaveable { mutableStateOf(false) }
    var tag by rememberSaveable { mutableStateOf("") }
    var target by rememberSaveable { mutableStateOf("") }
    var title by rememberSaveable { mutableStateOf("") }
    var notes by rememberSaveable { mutableStateOf("") }
    var pre by rememberSaveable { mutableStateOf(false) }
    var wasDraft by rememberSaveable { mutableStateOf(true) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmPublish by remember { mutableStateOf(false) }
    var tagTouched by remember { mutableStateOf(false) }

    // Fill the form once: from the release being edited, or the repository's default branch.
    LaunchedEffect(repo, existing) {
        if (filled) return@LaunchedEffect
        val e = (existing as? Load.Done)?.value
        val rp = (repo as? Load.Done)?.value
        if (id != null && e != null) {
            tag = e.tag; target = e.target; title = e.name.orEmpty(); notes = e.body.orEmpty()
            pre = e.prerelease; wasDraft = e.draft; filled = true
        } else if (id == null && rp != null) {
            target = rp.defaultBranch; filled = true
        }
    }

    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) scope.launch {
            val text = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                }.getOrNull()
            }
            if (text == null) error = "Couldn't read that file"
            else {
                notes = text.take(MAX_NOTES)
                if (title.isBlank()) Regex("^#\\s+(.+)$", RegexOption.MULTILINE).find(text)?.groupValues?.get(1)
                    ?.replace(Regex("<[^>]+>"), "")?.trim()?.take(MAX_IMPORTED_TITLE)?.let { title = it }
            }
        }
    }

    val tagError = tagProblem(tag.trim())
    fun save(draft: Boolean) {
        tagTouched = true
        if (tagError != null) return
        saving = true
        scope.launch {
            try {
                val t = tag.trim(); val tg = target.trim().ifBlank { (repo as? Load.Done)?.value?.defaultBranch ?: "main" }
                val r = if (id == null) gh.createRelease(owner, name, t, tg, title.trim(), notes, draft, pre)
                else gh.updateRelease(owner, name, id, t, tg, title.trim(), notes, draft, pre)
                ReleaseEvents.changed()
                onSaved(r.id, id == null)
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                error = friendly(e)
            } finally {
                saving = false
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (id == null) "Draft a release" else "Edit release") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.Close, "Close") } },
            )
        },
    ) { pad ->
        val ready = filled || (id == null && repo is Load.Failed)
        if (!ready) {
            Box(Modifier.fillMaxSize().padding(pad)) {
                LoadView(existing ?: repo, {}) { }
            }
            return@Scaffold
        }
        Column(
            Modifier.fillMaxSize().padding(pad).imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = tag, onValueChange = { tag = it.take(MAX_REF); tagTouched = true },
                    label = { Text("Tag") }, placeholder = { Text("RC-VII") }, singleLine = true,
                    isError = tagTouched && tagError != null,
                    supportingText = { if (tagTouched && tagError != null) Text(tagError) },
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = target, onValueChange = { target = it.take(MAX_REF) },
                    label = { Text("Branch") }, singleLine = true, modifier = Modifier.weight(1f),
                )
            }
            OutlinedTextField(
                value = title, onValueChange = { title = it.take(MAX_TITLE) },
                label = { Text("Title") }, placeholder = { Text("Octavia RC VII · Name") }, singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = notes, onValueChange = { notes = it.take(MAX_NOTES) },
                label = { Text("Release notes (Markdown)") }, minLines = 8, maxLines = 16,
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { importer.launch(arrayOf("text/*", "application/octet-stream")) }) {
                    Text("Import notes from .md file")
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Pre-release", style = MaterialTheme.typography.bodyLarge)
                    Text("Marks it as not ready for everyone", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = pre, onCheckedChange = { pre = it })
            }
            Spacer(Modifier.size(4.dp))
            Text(
                if (wasDraft) "Save as a draft first to attach your files, then publish from the release page."
                else "This release is published. Saving updates it straight away.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End)) {
                if (wasDraft) {
                    OutlinedButton(onClick = { tagTouched = true; if (tagError == null) confirmPublish = true }, enabled = !saving) { Text("Publish") }
                    Button(onClick = { save(draft = true) }, enabled = !saving) { Text(if (saving) "Saving…" else "Save draft") }
                } else {
                    Button(onClick = { save(draft = false) }, enabled = !saving) { Text(if (saving) "Saving…" else "Save") }
                }
            }
            Spacer(Modifier.size(24.dp))
        }
    }

    if (confirmPublish) AlertDialog(
        onDismissRequest = { confirmPublish = false },
        title = { Text("Publish now?") },
        text = { Text("This creates the tag ${tag.trim()} and makes the release public. To attach files first, tap Save draft instead.") },
        confirmButton = { TextButton(onClick = { confirmPublish = false; save(draft = false) }) { Text("Publish") } },
        dismissButton = { TextButton(onClick = { confirmPublish = false }) { Text("Cancel") } },
    )
    error?.let { msg ->
        AlertDialog(
            onDismissRequest = { error = null },
            title = { Text("Couldn't save") },
            text = { Text(msg) },
            confirmButton = { TextButton(onClick = { error = null }) { Text("OK") } },
        )
    }
}
