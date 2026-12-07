package com.adishura.octavia.data

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.UnknownHostException

class OctaviaTest {
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true; explicitNulls = false }

    @Test fun mergePageDropsDuplicates() {
        val merged = mergePage(listOf(1, 2, 3), listOf(3, 4, 4, 5)) { it }
        assertEquals(listOf(1, 2, 3, 4, 5), merged)
    }

    @Test fun lastPageDetection() {
        assertTrue(isLastPage(10, 1, 40))
        assertFalse(isLastPage(PER_PAGE, 1, 40))
        assertTrue(isLastPage(PER_PAGE, 20, 20))
    }

    @Test fun rateLimitMessage() {
        val msg = httpErrorMessage(403, "API rate limit exceeded", "0", "1700000000", null)
        assertTrue(msg.startsWith("GitHub's hourly limit is used up."))
        assertTrue(msg.contains("resets at"))
    }

    @Test fun secondaryLimitAndAuth() {
        assertTrue(httpErrorMessage(403, null, "40", null, "30").contains("30s"))
        assertTrue(httpErrorMessage(401, "Bad credentials", null, null, null).contains("sign in again"))
        assertEquals("Not found. It may be private or deleted.", httpErrorMessage(404, null, null, null, null))
    }

    @Test fun friendlyOffline() {
        assertEquals("You're offline. Check your connection.", friendly(UnknownHostException("api.github.com")))
    }

    @Test fun parsesRepoWithMissingAndNullFields() {
        val r = json.decodeFromString<Repo>(
            """{"id":1,"name":"Octavia","full_name":"Adishura-05/Octavia",
               "owner":{"login":"Adishura-05"},"description":null,"language":null,
               "license":null,"extra_field":true}""",
        )
        assertEquals("Adishura-05/Octavia", r.fullName)
        assertNull(r.description)
        assertEquals(0, r.stars)
        assertEquals("main", r.defaultBranch)
    }

    @Test fun parsesNotification() {
        val n = json.decodeFromString<Notification>(
            """{"id":"7","unread":true,"reason":"review_requested","updated_at":"2026-12-07T10:00:00Z",
               "subject":{"title":"Fix","type":"PullRequest","url":null},
               "repository":{"id":2,"name":"x","full_name":"a/x","owner":{"login":"a"}}}""",
        )
        assertTrue(n.unread)
        assertEquals("a/x", n.repository.fullName)
    }

    @Test fun parsesContributions() {
        val cal = parseContributions(
            json,
            """{"data":{"user":{"contributionsCollection":{"contributionCalendar":{
               "totalContributions":5,"weeks":[{"contributionDays":[
               {"contributionCount":2,"date":"2026-12-06","weekday":0},
               {"contributionCount":3,"date":"2026-12-07","weekday":1}]}]}}}}}""",
        )
        assertEquals(5, cal.total)
        assertEquals(2, cal.weeks[0].size)
    }

    @Test(expected = GitHubException::class)
    fun contributionsErrorThrows() {
        parseContributions(json, """{"errors":[{"message":"Could not resolve to a User"}]}""")
    }
}
