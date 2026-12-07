package com.adishura.octavia.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.painterResource
import com.adishura.octavia.R
import com.adishura.octavia.data.Repo

private data class Tab(val label: String, val icon: @Composable () -> Painter, val selected: @Composable () -> Painter)

private val tabs = listOf(
    Tab("Home", { rememberVectorPainter(Icons.Outlined.Home) }, { rememberVectorPainter(Icons.Filled.Home) }),
    Tab("Repos", { painterResource(R.drawable.ic_repo) }, { painterResource(R.drawable.ic_repo) }),
    Tab("Stars", { painterResource(R.drawable.ic_star_outline) }, { rememberVectorPainter(Icons.Filled.Star) }),
    Tab("Inbox", { rememberVectorPainter(Icons.Outlined.Notifications) }, { rememberVectorPainter(Icons.Filled.Notifications) }),
    Tab("Search", { rememberVectorPainter(Icons.Outlined.Search) }, { rememberVectorPainter(Icons.Filled.Search) }),
)

@Composable
fun MainScreen(
    onRepo: (Repo) -> Unit,
    onRepoName: (owner: String, name: String) -> Unit,
    onUser: (String) -> Unit,
    onSignOut: () -> Unit,
) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Scaffold(
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            NavigationBar {
                tabs.forEachIndexed { i, t ->
                    NavigationBarItem(
                        selected = tab == i,
                        onClick = { tab = i },
                        icon = { Icon(if (tab == i) t.selected() else t.icon(), t.label) },
                        label = { Text(t.label) },
                    )
                }
            }
        },
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(pad)) {
            when (tab) {
                0 -> HomeTab(onRepo, onSignOut)
                1 -> ReposTab(onRepo)
                2 -> StarsTab(onRepo)
                3 -> InboxTab(onRepoName)
                4 -> SearchTab(onRepo, onUser)
            }
        }
    }
}
