package com.adishura.octavia.ui.screens

import androidx.activity.compose.BackHandler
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
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RepoScreen(
    owner: String,
    name: String,
    onBack: () -> Unit,
    onUser: (String) -> Unit,
    onFile: (repo: Repo, item: ContentItem) -> Unit,
) {
    val gh = LocalGitHub.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var reload by rememberSaveable { mutableIntStateOf(0) }
    val repo = rememberLoad("repo", owner, name, reload) { gh.repo(owner, name) }
    var starred by remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(owner, name) { starred = runCatching { gh.isStarred(owner, name) }.getOrNull() }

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
        Column(Modifier.fillMaxSize().padding(pad)) {
            LoadView(repo, { reload++ }) { r ->
                var tab by rememberSaveable { mutableIntStateOf(0) }
                RepoHeader(r, onUser)
                PrimaryTabRow(selectedTabIndex = tab) {
                    Tab(tab == 0, { tab = 0 }, text = { Text("README") })
                    Tab(tab == 1, { tab = 1 }, text = { Text("Files") })
                }
                if (tab == 0) ReadmeTab(r) else FilesTab(r) { onFile(r, it) }
            }
        }
    }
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
        if (repo.topics.isNotEmpty() || repo.license?.spdx != null) {
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                repo.license?.spdx?.takeIf { it != "NOASSERTION" }?.let { AssistChip(onClick = {}, label = { Text(it) }) }
                repo.topics.take(8).forEach { AssistChip(onClick = {}, label = { Text(it) }) }
            }
        }
        Spacer(Modifier.size(8.dp))
        RepoStats(repo)
    }
}

@Composable
private fun ReadmeTab(repo: Repo) {
    val gh = LocalGitHub.current
    val html = rememberLoad("readme", repo.fullName) { gh.readmeHtml(repo.owner.login, repo.name) }
    LoadView(html) {
        if (it == null) EmptyView("This repository has no README")
        else HtmlView(
            it,
            baseUrl = "https://raw.githubusercontent.com/${repo.fullName}/${repo.defaultBranch}/",
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun FilesTab(repo: Repo, onFile: (ContentItem) -> Unit) {
    val gh = LocalGitHub.current
    var path by rememberSaveable { mutableStateOf("") }
    var reload by rememberSaveable { mutableIntStateOf(0) }
    val items = rememberLoad("files", repo.fullName, path, reload) { gh.contents(repo.owner.login, repo.name, path) }
    BackHandler(enabled = path.isNotEmpty()) { path = path.substringBeforeLast('/', "") }

    Column(Modifier.fillMaxSize()) {
        // Breadcrumb
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = { path = "" }) { Text(repo.name) }
            val parts = path.split('/').filter { it.isNotEmpty() }
            parts.forEachIndexed { i, part ->
                Text("/", color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton(onClick = { path = parts.take(i + 1).joinToString("/") }) { Text(part) }
            }
        }
        HorizontalDivider()
        LoadView(items, { reload++ }) { list ->
            if (list.isEmpty()) EmptyView("Empty folder")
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
                        onClick = { if (dir) path = item.path else onFile(item) },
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
