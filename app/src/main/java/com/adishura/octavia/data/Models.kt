package com.adishura.octavia.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class User(
    val login: String,
    val name: String? = null,
    @SerialName("avatar_url") val avatarUrl: String = "",
    val bio: String? = null,
    val company: String? = null,
    val location: String? = null,
    val blog: String? = null,
    @SerialName("public_repos") val publicRepos: Int = 0,
    val followers: Int = 0,
    val following: Int = 0,
    @SerialName("html_url") val htmlUrl: String = "",
    val type: String = "User",
)

@Serializable
data class Owner(
    val login: String,
    @SerialName("avatar_url") val avatarUrl: String = "",
    val type: String = "User",
)

@Serializable
data class Repo(
    val id: Long,
    val name: String,
    @SerialName("full_name") val fullName: String,
    val owner: Owner,
    val description: String? = null,
    @SerialName("stargazers_count") val stars: Int = 0,
    @SerialName("forks_count") val forks: Int = 0,
    @SerialName("open_issues_count") val openIssues: Int = 0,
    @SerialName("watchers_count") val watchers: Int = 0,
    val language: String? = null,
    val private: Boolean = false,
    val fork: Boolean = false,
    @SerialName("default_branch") val defaultBranch: String = "main",
    @SerialName("updated_at") val updatedAt: String? = null,
    @SerialName("html_url") val htmlUrl: String = "",
    val license: License? = null,
    val topics: List<String> = emptyList(),
)

@Serializable
data class License(val name: String? = null, @SerialName("spdx_id") val spdx: String? = null)

@Serializable
data class ContentItem(
    val name: String,
    val path: String,
    val type: String,
    val size: Long = 0,
    @SerialName("download_url") val downloadUrl: String? = null,
    @SerialName("html_url") val htmlUrl: String? = null,
)

@Serializable
data class Notification(
    val id: String,
    val unread: Boolean = false,
    val reason: String = "",
    @SerialName("updated_at") val updatedAt: String = "",
    val subject: Subject,
    val repository: Repo,
)

@Serializable
data class Subject(val title: String, val type: String, val url: String? = null)

@Serializable
data class SearchResult<T>(
    @SerialName("total_count") val totalCount: Int = 0,
    val items: List<T> = emptyList(),
)

data class ContributionDay(val date: String, val count: Int, val weekday: Int)

data class ContributionCalendar(
    val total: Int,
    val weeks: List<List<ContributionDay>>,
)
