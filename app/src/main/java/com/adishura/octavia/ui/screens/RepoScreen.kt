package com.adishura.octavia.ui.screens

import androidx.activity.compose.BackHandler
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import android.view.DragAndDropPermissions
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draganddrop.toAndroidDragEvent
import androidx.lifecycle.viewmodel.compose.viewModel
import com.adishura.octavia.ui.upload.Phase
import com.adishura.octavia.data.Release
import com.adishura.octavia.ui.components.rememberPager
import com.adishura.octavia.ui.components.AutoLoad
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.filled.Add
import com.adishura.octavia.ui.upload.UploadSheet
import com.adishura.octavia.ui.upload.UploadViewModel
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.adishura.octavia.R
import com.adishura.octavia.data.ContentItem
import com.adishura.octavia.data.Repo
import com.adishura.octavia.ui.components.Avatar
import com.adishura.octavia.ui.components.EmptyView
import com.adishura.octavia.ui.components.HtmlView
import com.adishura.octavia.ui.components.ListRow
import com.adishura.octavia.ui.components.LoadView
import com.adishura.octavia.ui.components.LocalGitHub
import com.adishura.octavia.ui.components.RepoStats
import com.adishura.octavia.ui.components.Tag
import com.adishura.octavia.ui.components.openUrl
import com.adishura.octavia.ui.components.rememberLoad
import com.adishura.octavia.ui.components.Load
import com.adishura.octavia.ui.components.PullState
import com.adishura.octavia.ui.components.PullRefreshBox
import com.adishura.octavia.ui.components.rememberPullState
import com.adishura.octavia.ui.components.keepingLast
import androidx.compose.foundation.verticalScroll
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun RepoScreen(
    owner: String,
    name: String,
    onBack: () -> Unit,
    onUser: (String) -> Unit,
    onFile: (repo: Repo, item: ContentItem) -> Unit,
    shared: List<Uri> = emptyList(),
    onSharedDone: () -> Unit = {},
    onRelease: (Long) -> Unit = {},
    onNewRelease: () -> Unit = {},
) {
    val gh = LocalGitHub.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var reload by rememberSaveable { mutableIntStateOf(0) }
    // Arriving from "Share to Octavia" opens the Files tab so a folder can be picked.
    var tab by rememberSaveable { mutableIntStateOf(if (shared.isNotEmpty()) 1 else 0) }
    var path by rememberSaveable { mutableStateOf("") }
    // Everything on this page reloads together on pull-to-refresh; old content stays until new arrives.
    val (repo, repoBusy) = rememberLoad("repo", owner, name, reload) { gh.repo(owner, name) }.keepingLast()
    val (readme, readmeBusy) = rememberLoad("readme", owner, name, reload) { gh.readmeHtml(owner, name) }.keepingLast()
    val (files, filesBusy) = rememberLoad("files", owner, name, path, reload) { gh.contents(owner, name, path) }.keepingLast()
    val releaseVersion by ReleaseEvents.version.collectAsState()
    val releasePager = rememberPager<Release>("releases", owner, name, reload, releaseVersion, key = { it.id }) { gh.releases(owner, name, it) }
    val latestRelease = rememberLoad("latestRelease", owner, name, reload, releaseVersion) { gh.latestReleaseId(owner, name) }
    val refreshing = repoBusy || (tab == 0 && readmeBusy) || (tab == 1 && filesBusy)
    var starred by remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(owner, name, reload) { starred = runCatching { gh.isStarred(owner, name) }.getOrNull() }
    val pull = rememberPullState()

    // ---- Upload ----
    val uploads: UploadViewModel = viewModel()
    val uploadState by uploads.state.collectAsState()
    val uploaded by uploads.uploadedCount.collectAsState()
    LaunchedEffect(uploaded) { if (uploaded > 0) reload++ }
    val loaded = (repo as? Load.Done)?.value
    val canUpload = loaded?.permissions?.push == true
    val resolver = context.contentResolver
    fun upload(uris: List<Uri>, perms: DragAndDropPermissions? = null) {
        val r = loaded ?: return run { perms?.release() }
        uploads.prepare(gh, resolver, r.owner.login, r.name, r.defaultBranch, path, uris, perms)
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) upload(uris)
    }
    LaunchedEffect(uploadState.phase, shared) {
        // Shared files are done once their upload sheet closes.
        if (shared.isNotEmpty() && uploadState.phase == Phase.Hidden && uploaded > 0) onSharedDone()
    }
    var dragOver by remember { mutableStateOf(false) }
    val activity = context.findActivity()
    val dropTarget = remember(loaded, path, canUpload) {
        object : DragAndDropTarget {
            override fun onDrop(event: DragAndDropEvent): Boolean {
                dragOver = false
                if (!canUpload) return false
                val e = event.toAndroidDragEvent()
                val perms = runCatching { activity?.requestDragAndDropPermissions(e) }.getOrNull()
                val clip = e.clipData
                val uris = clip?.let { c -> (0 until c.itemCount).mapNotNull { c.getItemAt(it).uri } }.orEmpty()
                if (uris.isEmpty()) { perms?.release(); return false }
                tab = 1
                upload(uris, perms)
                return true
            }
            override fun onEntered(event: DragAndDropEvent) { dragOver = canUpload }
            override fun onExited(event: DragAndDropEvent) { dragOver = false }
            override fun onEnded(event: DragAndDropEvent) { dragOver = false }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                },
                actions = {
                    starred?.let { s ->
                        IconToggleButton(checked = s, onCheckedChange = { want ->
                            starred = want
                            scope.launch {
                                runCatching { gh.setStarred(owner, name, want) }.onFailure { starred = !want }
                            }
                        }) {
                            if (s) Icon(Icons.Filled.Star, "Unstar", tint = MaterialTheme.colorScheme.primary)
                            else Icon(painterResource(R.drawable.ic_star_outline), "Star")
                        }
                    }
                    IconButton(onClick = { openUrl(context, "https://github.com/$owner/$name") }) {
                        Icon(painterResource(R.drawable.ic_open_in_new), "Open on GitHub")
                    }
                },
            )
        },
    ) { pad ->
        PullRefreshBox(
            refreshing = refreshing,
            onRefresh = { reload++ },
            state = pull,
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
                .dragAndDropTarget(shouldStartDragAndDrop = { true }, target = dropTarget),
        ) {
            Column(Modifier.fillMaxSize()) {
                LoadView(repo, { reload++ }) { r ->
                    // The header scrolls (by zero) so a pull on it also reaches the refresh box.
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        RepoHeader(r, onUser)
                    }
                    PrimaryTabRow(selectedTabIndex = tab) {
                        Tab(tab == 0, { tab = 0 }, text = { Text("README") })
                        Tab(tab == 1, { tab = 1 }, text = { Text("Files") })
                        Tab(tab == 2, { tab = 2 }, text = { Text("Releases") })
                    }
                    if (tab == 0) ReadmeTab(r, readme, pull)
                    else if (tab == 2) {
                        val rs by releasePager.state.collectAsState()
                        val list = rememberLazyListState()
                        AutoLoad(list, releasePager)
                        LazyColumn(Modifier.fillMaxSize(), state = list) {
                            releaseItems(rs, releasePager, (latestRelease as? Load.Done)?.value) { onRelease(it.id) }
                            item { Spacer(Modifier.size(88.dp)) }
                        }
                    }
                    else {
                        if (shared.isNotEmpty() && canUpload) ShareBanner(shared.size)
                        if (shared.isNotEmpty() && loaded != null && !canUpload) ShareBanner(-1)
                        FilesTab(r, files, path, { path = it }, { reload++ }) { onFile(r, it) }
                    }
                }
            }
            if (tab == 2 && canUpload) {
                ExtendedFloatingActionButton(
                    onClick = onNewRelease,
                    icon = { Icon(Icons.Filled.Add, null) },
                    text = { Text("Draft release") },
                    modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
                )
            }
            if (tab == 1 && canUpload && uploadState.phase == Phase.Hidden) {
                ExtendedFloatingActionButton(
                    onClick = { if (shared.isNotEmpty()) upload(shared) else picker.launch(arrayOf("*/*")) },
                    icon = { Icon(painterResource(R.drawable.ic_upload), null) },
                    text = { Text(if (shared.isNotEmpty()) "Upload here" else "Upload") },
                    modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
                )
            }
            if (dragOver) DropOverlay(path)
        }
    }
    UploadSheet(
        vm = uploads,
        onUpload = { uploads.start(gh, resolver) },
        onRetry = { uploads.retryFailed(gh, resolver) },
    )
}

@Composable
private fun ShareBanner(count: Int) {
    Surface(
        color = if (count < 0) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Text(
            if (count < 0) "You can't upload to this repository. Go back and pick one you own."
            else "Open the folder for your ${if (count == 1) "file" else "$count files"}, then tap Upload here.",
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(14.dp),
        )
    }
}

@Composable
private fun DropOverlay(path: String) {
    Box(
        Modifier
            .fillMaxSize()
            .padding(12.dp)
            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f), MaterialTheme.shapes.extraLarge)
            .border(2.dp, MaterialTheme.colorScheme.primary, MaterialTheme.shapes.extraLarge),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(painterResource(R.drawable.ic_upload), null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
            Spacer(Modifier.size(12.dp))
            Text("Drop to upload", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
            Text("to /${path}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
private fun RepoHeader(repo: Repo, onUser: (String) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        TextButton(onClick = { onUser(repo.owner.login) }, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
            Avatar(repo.owner.avatarUrl, 22)
            Spacer(Modifier.width(8.dp))
            Text(repo.owner.login, style = MaterialTheme.typography.labelLarge)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(repo.name, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f, fill = false))
            Spacer(Modifier.width(8.dp))
            if (repo.private) Tag("Private") else Tag("Public")
        }
        repo.description?.takeIf { it.isNotBlank() }?.let {
            Spacer(Modifier.size(6.dp))
            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 4, overflow = TextOverflow.Ellipsis)
        }
        val license = repo.license?.let { l -> l.spdx?.takeIf { it != "NOASSERTION" } ?: l.name }
        if (repo.topics.isNotEmpty() || license != null) {
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                license?.let { AssistChip(onClick = {}, label = { Text(it) }) }
                repo.topics.take(8).forEach { AssistChip(onClick = {}, label = { Text(it) }) }
            }
        }
        Spacer(Modifier.size(8.dp))
        RepoStats(repo)
    }
}

@Composable
private fun ReadmeTab(repo: Repo, html: Load<String?>, pull: PullState) {
    LoadView(html) {
        if (it == null) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                EmptyView("This repository has no README")
            }
        } else HtmlView(
            it,
            baseUrl = "https://raw.githubusercontent.com/${repo.fullName}/${repo.defaultBranch}/",
            modifier = Modifier.fillMaxSize(),
            pull = pull,
        )
    }
}

@Composable
private fun FilesTab(
    repo: Repo,
    items: Load<List<ContentItem>>,
    path: String,
    setPath: (String) -> Unit,
    retry: () -> Unit,
    onFile: (ContentItem) -> Unit,
) {
    BackHandler(enabled = path.isNotEmpty()) { setPath(path.substringBeforeLast('/', "")) }

    Column(Modifier.fillMaxSize()) {
        // Breadcrumb
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = { setPath("") }) { Text(repo.name) }
            val parts = path.split('/').filter { it.isNotEmpty() }
            parts.forEachIndexed { i, part ->
                Text("/", color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton(onClick = { setPath(parts.take(i + 1).joinToString("/")) }) { Text(part) }
            }
        }
        HorizontalDivider()
        LoadView(items, retry) { list ->
            if (list.isEmpty()) Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) { EmptyView("Empty folder") }
            else LazyColumn(Modifier.fillMaxSize()) {
                items(list, key = { it.path }) { item ->
                    val dir = item.type == "dir"
                    ListRow(
                        title = item.name,
                        subtitle = if (dir) null else size(item.size),
                        leading = {
                            Icon(
                                painterResource(if (dir) R.drawable.ic_folder else R.drawable.ic_file),
                                null,
                                tint = if (dir) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        },
                        onClick = { if (dir) setPath(item.path) else onFile(item) },
                    )
                }
            }
        }
    }
}

fun size(bytes: Long): String = when {
    bytes >= 1_048_576 -> String.format(java.util.Locale.US, "%.1f MB", bytes / 1_048_576f)
    bytes >= 1024 -> String.format(java.util.Locale.US, "%.1f KB", bytes / 1024f)
    else -> "$bytes B"
}
