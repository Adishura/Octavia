package com.adishura.octavia.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.adishura.octavia.data.ContributionCalendar
import com.adishura.octavia.data.User
import com.adishura.octavia.ui.components.Avatar
import com.adishura.octavia.ui.components.ContributionCard
import com.adishura.octavia.ui.components.Load
import com.adishura.octavia.ui.components.compact

/** Profile header and contribution chart, shared by Home and other users' pages. */
fun LazyListScope.profileItems(
    user: User,
    contributions: Load<ContributionCalendar>,
    reposTitle: String,
) {
    item(key = "__header") { ProfileHeader(user) }
    if (user.type == "User") item(key = "__chart") { ContributionCard(contributions) }
    item(key = "__title") {
        Text(
            reposTitle,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(start = 20.dp, top = 16.dp, bottom = 4.dp),
        )
    }
}

@Composable
private fun ProfileHeader(user: User) {
    Column(Modifier.fillMaxWidth().padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(user.avatarUrl, 76)
            Spacer(Modifier.width(16.dp))
            Column {
                Text(user.name ?: user.login, style = MaterialTheme.typography.headlineSmall)
                Text("@${user.login}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        user.bio?.takeIf { it.isNotBlank() }?.let {
            Spacer(Modifier.size(12.dp))
            Text(it, style = MaterialTheme.typography.bodyMedium)
        }
        val meta = listOfNotNull(user.company, user.location, user.blog?.takeIf { it.isNotBlank() })
        if (meta.isNotEmpty()) {
            Spacer(Modifier.size(8.dp))
            Text(meta.joinToString("  ·  "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.size(14.dp))
        Row {
            Stat(compact(user.followers), "followers")
            Spacer(Modifier.width(20.dp))
            Stat(compact(user.following), "following")
            Spacer(Modifier.width(20.dp))
            Stat(compact(user.publicRepos), "repos")
        }
    }
}

@Composable
private fun Stat(value: String, label: String) {
    Row(verticalAlignment = Alignment.Bottom) {
        Text(value, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.width(4.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
