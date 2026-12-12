package com.adishura.octavia.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.adishura.octavia.R
import com.adishura.octavia.data.MAX_QUERY
import com.adishura.octavia.data.Repo
import com.adishura.octavia.ui.components.AutoLoad
import com.adishura.octavia.ui.components.Avatar
import com.adishura.octavia.ui.components.EmptyView
import com.adishura.octavia.ui.components.ListRow
import com.adishura.octavia.ui.components.Load
import com.adishura.octavia.ui.components.LoadView
import com.adishura.octavia.ui.components.LocalGitHub
import com.adishura.octavia.ui.components.RepoCard
import com.adishura.octavia.ui.components.ago
import com.adishura.octavia.ui.components.pagedItems
import com.adishura.octavia.ui.components.rememberLoad
import com.adishura.octavia.ui.components.rememberPager
import kotlinx.coroutines.launch

/** Compact top bar that tucks away while scrolling down, plus pull-to-refresh. Shared by every tab. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TabScaffold(
    title: String,
    onRefresh: () -> Unit,
    actions: @Composable () -> Unit = {},
    content: @Composable () -> Unit,
) {
    val scroll = TopAppBarDefaults.enterAlwaysScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                title = { Text(title, style = MaterialTheme.typography.titleLarge) },
                actions = { actions() },
                scrollBehavior = scroll,
            )
        },
    ) { pad ->
        PullToRefreshBox(
            isRefreshing = false,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize().padding(pad),
        ) { content() }
    }
}

@Composable
fun HomeTab(onRepo: (Repo) -> Unit, onSignOut: () -> Unit) {
    val gh = LocalGitHub.current
    var reload by rememberSaveable { mutableIntStateOf(0) }
    var confirm by remember { mutableStateOf(false) }
    val me = rememberLoad("me", reload) { gh.me() }
    val login = (me as? Load.Done)?.value?.login
    val chart = rememberLoad("chart", login, reload) {
        gh.contributions(login ?: throw IllegalStateException("Loading…"))
    }
    val repos = rememberLoad("recent", reload) { gh.myRepos(1).take(8) }

    TabScaffold(
        title = "Octavia",
        onRefresh = { reload++ },
        actions = {
            IconButton(onClick = { confirm = true }) {
                Icon(painterResource(R.drawable.ic_logout), "Sign out")
            }
        },
    ) {
        LoadView(me, onRetry = { reload++ }) { user ->
            LazyColumn(Modifier.fillMaxSize()) {
                profileItems(user, chart, "Recently updated")
                when (repos) {
                    Load.Loading -> item { Text("Loading repositories…", Modifier.padding(20.dp), color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    is Load.Failed -> item { Text(repos.message, Modifier.padding(20.dp)) }
                    is Load.Done -> items(repos.value, key = { it.id }) { RepoCard(it) { onRepo(it) } }
                }
                item { Spacer(Modifier.size(16.dp)) }
            }
        }
    }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Sign out?") },
            text = { Text("Your token will be removed from this device.") },
            confirmButton = { TextButton(onClick = { confirm = false; onSignOut() }) { Text("Sign out") } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } },
        )
    }
}

@Composable
fun ReposTab(onRepo: (Repo) -> Unit) {
    val gh = LocalGitHub.current
    var reload by rememberSaveable { mutableIntStateOf(0) }
    var filter by rememberSaveable { mutableStateOf("All") }
    val visibility = when (filter) { "Public" -> "public"; "Private" -> "private"; else -> "all" }
    val pager = rememberPager<Repo>("repos", visibility, reload, key = { it.id }) { gh.myRepos(it, visibility) }
    val state by pager.state.collectAsState()
    val shown = if (filter == "Forks") state.copy(items = state.items.filter { it.fork }) else state
    val list = rememberLazyListState()
    AutoLoad(list, pager)

    TabScaffold("Repositories", { reload++ }) {
        LazyColumn(Modifier.fillMaxSize(), state = list) {
            item(key = "__filters") {
                Row(
                    Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf("All", "Public", "Private", "Forks").forEach {
                        FilterChip(selected = filter == it, onClick = { filter = it }, label = { Text(it) })
                    }
                }
            }
            pagedItems(shown, pager, { it.id }, "No repositories here") { RepoCard(it) { onRepo(it) } }
        }
    }
}

@Composable
fun StarsTab(onRepo: (Repo) -> Unit) {
    val gh = LocalGitHub.current
    var reload by rememberSaveable { mutableIntStateOf(0) }
    val pager = rememberPager<Repo>("stars", reload, key = { it.id }) { gh.starred(it) }
    val state by pager.state.collectAsState()
    val list = rememberLazyListState()
    AutoLoad(list, pager)
    TabScaffold("Stars", { reload++ }) {
        LazyColumn(Modifier.fillMaxSize(), state = list) {
            pagedItems(state, pager, { it.id }, "You haven't starred anything yet") { RepoCard(it) { onRepo(it) } }
        }
    }
}

@Composable
fun InboxTab(onRepo: (owner: String, name: String) -> Unit) {
    val gh = LocalGitHub.current
    val scope = rememberCoroutineScope()
    var reload by rememberSaveable { mutableIntStateOf(0) }
    var showAll by rememberSaveable { mutableStateOf(false) }
    val pager = rememberPager<com.adishura.octavia.data.Notification>(
        "inbox", showAll, reload, key = { it.id },
    ) { gh.notifications(showAll, it) }
    val state by pager.state.collectAsState()
    val list = rememberLazyListState()
    AutoLoad(list, pager)

    TabScaffold(
        "Inbox", { reload++ },
        actions = {
            IconButton(onClick = { scope.launch { runCatching { gh.markAllRead() }; reload++ } }) {
                Icon(painterResource(R.drawable.ic_done_all), "Mark all as read")
            }
        },
    ) {
        LazyColumn(Modifier.fillMaxSize(), state = list) {
            item(key = "__filters") {
                Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = !showAll, onClick = { showAll = false }, label = { Text("Unread") })
                    FilterChip(selected = showAll, onClick = { showAll = true }, label = { Text("All") })
                }
            }
            pagedItems(state, pager, { it.id }, "All caught up") { n ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = CircleShape,
                        color = if (n.unread) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                        modifier = Modifier.padding(start = 10.dp).size(8.dp),
                    ) {}
                    Column(Modifier.weight(1f)) {
                        ListRow(
                            title = n.subject.title,
                            subtitle = "${n.repository.fullName} · ${n.subject.type} · ${n.reason.replace('_', ' ')} · ${ago(n.updatedAt)}",
                            leading = { Avatar(n.repository.owner.avatarUrl, 36) },
                            onClick = {
                                scope.launch { runCatching { gh.markRead(n.id) } }
                                onRepo(n.repository.owner.login, n.repository.name)
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SearchTab(onRepo: (Repo) -> Unit, onUser: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    var query by rememberSaveable { mutableStateOf("") }
    var mode by rememberSaveable { mutableIntStateOf(0) }
    var reload by rememberSaveable { mutableIntStateOf(0) }

    TabScaffold("Search", { reload++ }) {
        Column(Modifier.fillMaxSize()) {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.take(MAX_QUERY) },
                placeholder = { Text(if (mode == 0) "Search repositories" else "Search people") },
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                trailingIcon = {
                    if (text.isNotEmpty()) IconButton(onClick = { text = ""; query = "" }) { Icon(Icons.Filled.Clear, "Clear") }
                },
                singleLine = true,
                shape = CircleShape,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { query = text.trim() }),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            )
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(16.dp)) {
                listOf("Repositories", "People").forEachIndexed { i, label ->
                    SegmentedButton(
                        selected = mode == i,
                        onClick = { mode = i },
                        shape = SegmentedButtonDefaults.itemShape(i, 2),
                    ) { Text(label) }
                }
            }
            when {
                query.isBlank() -> EmptyView("Type something and press search")
                mode == 0 -> RepoResults(query, reload, onRepo)
                else -> UserResults(query, reload, onUser)
            }
        }
    }
}

// GitHub search stops at 1,000 results = 20 pages of 50.
@Composable
private fun RepoResults(query: String, reload: Int, onRepo: (Repo) -> Unit) {
    val gh = LocalGitHub.current
    val pager = rememberPager<Repo>("searchRepos", query, reload, maxPages = 20, key = { it.id }) { gh.searchRepos(query, it) }
    val state by pager.state.collectAsState()
    val list = rememberLazyListState()
    AutoLoad(list, pager)
    LazyColumn(Modifier.fillMaxSize(), state = list) {
        pagedItems(state, pager, { it.id }, "No repositories found") { RepoCard(it) { onRepo(it) } }
    }
}

@Composable
private fun UserResults(query: String, reload: Int, onUser: (String) -> Unit) {
    val gh = LocalGitHub.current
    val pager = rememberPager<com.adishura.octavia.data.Owner>(
        "searchUsers", query, reload, maxPages = 20, key = { it.login },
    ) { gh.searchUsers(query, it) }
    val state by pager.state.collectAsState()
    val list = rememberLazyListState()
    AutoLoad(list, pager)
    LazyColumn(Modifier.fillMaxSize(), state = list) {
        pagedItems(state, pager, { it.login }, "No people found") { u ->
            ListRow(u.login, u.type, leading = { Avatar(u.avatarUrl, 40) }) { onUser(u.login) }
        }
    }
}
