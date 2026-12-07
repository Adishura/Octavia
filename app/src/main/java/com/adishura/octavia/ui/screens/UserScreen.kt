package com.adishura.octavia.ui.screens

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import com.adishura.octavia.R
import com.adishura.octavia.data.Repo
import com.adishura.octavia.ui.components.LoadView
import com.adishura.octavia.ui.components.LocalGitHub
import com.adishura.octavia.ui.components.openUrl
import com.adishura.octavia.ui.components.rememberLoad
import com.adishura.octavia.ui.components.rememberPager
import com.adishura.octavia.ui.components.pagedItems
import com.adishura.octavia.ui.components.AutoLoad
import com.adishura.octavia.ui.components.RepoCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserScreen(login: String, onBack: () -> Unit, onRepo: (Repo) -> Unit) {
    val gh = LocalGitHub.current
    val context = LocalContext.current
    var reload by rememberSaveable { mutableIntStateOf(0) }
    val user = rememberLoad("user", login, reload) { gh.user(login) }
    val chart = rememberLoad("chart", login, reload) { gh.contributions(login) }
    val pager = rememberPager<Repo>("repos", login, reload, key = { it.id }) { gh.userRepos(login, it) }
    val state by pager.state.collectAsState()
    val list = rememberLazyListState()
    AutoLoad(list, pager)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(login) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                actions = {
                    IconButton(onClick = { openUrl(context, "https://github.com/$login") }) {
                        Icon(painterResource(R.drawable.ic_open_in_new), "Open on GitHub")
                    }
                },
            )
        },
    ) { pad ->
        LoadView(user, { reload++ }) { u ->
            LazyColumn(Modifier.fillMaxSize().padding(pad), state = list) {
                profileItems(u, chart, "Repositories")
                pagedItems(state, pager, { it.id }, "No public repositories") { RepoCard(it) { onRepo(it) } }
            }
        }
    }
}
