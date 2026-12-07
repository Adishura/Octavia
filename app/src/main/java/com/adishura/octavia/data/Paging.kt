package com.adishura.octavia.data

const val PER_PAGE = 50

/** Appends a page, dropping items already shown (lists can shift while paging). */
fun <T, K> mergePage(existing: List<T>, page: List<T>, key: (T) -> K): List<T> {
    val seen = existing.mapTo(HashSet()) { key(it) }
    return existing + page.filter { seen.add(key(it)) }
}

/** True when there is nothing after this page. */
fun isLastPage(pageSize: Int, page: Int, maxPages: Int): Boolean =
    pageSize < PER_PAGE || page >= maxPages
