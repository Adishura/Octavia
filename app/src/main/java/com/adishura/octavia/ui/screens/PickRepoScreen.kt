package com.adishura.octavia.ui.screens

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.adishura.octavia.data.Repo
import com.adishura.octavia.ui.components.AutoLoad
import com.adishura.octavia.ui.components.LocalGitHub
import com.adishura.octavia.ui.components.RepoCard
import com.adishura.octavia.ui.components.pagedItems
import com.adishura.octavia.ui.components.rememberPager

/** First step of "Share to Octavia": choose which repository the files go to. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PickRepoScreen(count: Int, onPick: (Repo) -> Unit, onCancel: () -> Unit) {
    val gh = LocalGitHub.current
    var filter by rememberSaveable { mutableStateOf("") }
    val pager = rememberPager<Repo>("pickRepos", key = { it.id }) { gh.myRepos(it) }
    val state by pager.state.collectAsState()
    val list = rememberLazyListState()
    AutoLoad(list, pager)
    // Only repositories the user can write to.
    val shown = state.copy(
        items = state.items.filter {
            it.permissions?.push == true && (filter.isBlank() || it.name.contains(filter.trim(), ignoreCase = true))
        },
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (count == 1) "Upload 1 file to…" else "Upload $count files to…") },
                navigationIcon = { IconButton(onClick = onCancel) { Icon(Icons.Filled.Close, "Cancel") } },
            )
        },
    ) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(pad), state = list) {
            item(key = "__filter") {
                OutlinedTextField(
                    value = filter,
                    onValueChange = { filter = it.take(100) },
                    placeholder = { Text("Filter your repositories") },
                    leadingIcon = { Icon(Icons.Filled.Search, null) },
                    singleLine = true,
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
            pagedItems(shown, pager, { it.id }, "No repositories you can upload to") { RepoCard(it) { onPick(it) } }
        }
    }
}
