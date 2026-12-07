package com.adishura.octavia.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.adishura.octavia.data.friendly
import com.adishura.octavia.data.isLastPage
import com.adishura.octavia.data.mergePage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

sealed interface Load<out T> {
    data object Loading : Load<Nothing>
    data class Done<T>(val value: T) : Load<T>
    data class Failed(val message: String) : Load<Nothing>
}

/**
 * Holds every screen's data in a ViewModel, so it survives rotation and switching apps,
 * and requests keep running in the ViewModel's scope instead of being cut off mid-way.
 * Each [name] holds one entry; when its keys change, the old request is cancelled.
 */
class LoadStore : ViewModel() {
    private class Entry(val keys: String, val flow: StateFlow<*>, val job: Job?, val pager: Pager<*>?)
    private val entries = HashMap<String, Entry>()

    @Suppress("UNCHECKED_CAST")
    fun <T> load(name: String, keys: String, block: suspend () -> T): StateFlow<Load<T>> {
        entries[name]?.let { if (it.keys == keys && it.pager == null) return it.flow as StateFlow<Load<T>> }
        entries.remove(name)?.job?.cancel()
        val flow = MutableStateFlow<Load<T>>(Load.Loading)
        val job = viewModelScope.launch {
            flow.value = try {
                Load.Done(block())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Load.Failed(friendly(e))
            }
        }
        entries[name] = Entry(keys, flow, job, null)
        return flow
    }

    @Suppress("UNCHECKED_CAST")
    fun <T> pager(name: String, keys: String, maxPages: Int, key: (T) -> Any, fetch: suspend (Int) -> List<T>): Pager<T> {
        entries[name]?.let { if (it.keys == keys && it.pager != null) return it.pager as Pager<T> }
        entries.remove(name)?.let { it.job?.cancel(); it.pager?.cancel() }
        val p = Pager(viewModelScope, maxPages, key, fetch)
        entries[name] = Entry(keys, p.state, null, p)
        p.loadMore()
        return p
    }
}

data class PageState<T>(
    val items: List<T> = emptyList(),
    val page: Int = 0,
    val loading: Boolean = false,
    val end: Boolean = false,
    val error: String? = null,
)

/** Loads a list page by page as the user scrolls. All state changes happen on the main thread. */
class Pager<T>(
    private val scope: CoroutineScope,
    private val maxPages: Int,
    private val key: (T) -> Any,
    private val fetch: suspend (Int) -> List<T>,
) {
    private val _state = MutableStateFlow(PageState<T>())
    val state: StateFlow<PageState<T>> = _state
    private var job: Job? = null

    fun loadMore() {
        val s = _state.value
        if (s.loading || s.end || s.error != null) return
        _state.value = s.copy(loading = true)
        job = scope.launch {
            val next = s.page + 1
            _state.value = try {
                val items = fetch(next)
                PageState(
                    items = mergePage(s.items, items, key),
                    page = next,
                    end = isLastPage(items.size, next, maxPages),
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                s.copy(loading = false, error = friendly(e))
            }
        }
    }

    fun retry() {
        _state.value = _state.value.copy(error = null)
        loadMore()
    }

    fun refresh() {
        job?.cancel()
        _state.value = PageState()
        loadMore()
    }

    fun cancel() { job?.cancel() }
}

@Composable
fun <T> rememberLoad(name: String, vararg keys: Any?, block: suspend () -> T): Load<T> {
    val store: LoadStore = viewModel()
    val k = keys.joinToString("|")
    val flow = remember(name, k) { store.load(name, k, block) }
    return flow.collectAsState().value
}

@Composable
fun <T> rememberPager(
    name: String,
    vararg keys: Any?,
    maxPages: Int = 40,
    key: (T) -> Any,
    fetch: suspend (Int) -> List<T>,
): Pager<T> {
    val store: LoadStore = viewModel()
    val k = keys.joinToString("|")
    return remember(name, k) { store.pager(name, k, maxPages, key, fetch) }
}

/** Asks for the next page when the user nears the end of the list. */
@Composable
fun <T> AutoLoad(list: LazyListState, pager: Pager<T>) {
    val state by pager.state.collectAsState()
    val nearEnd by remember(list) {
        derivedStateOf {
            val info = list.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            info.totalItemsCount == 0 || last >= info.totalItemsCount - 5
        }
    }
    LaunchedEffect(nearEnd, state.items.size, state.loading) {
        if (nearEnd) pager.loadMore()
    }
}

/** Adds the loaded items plus a footer (spinner, error with retry, or empty message). */
fun <T> LazyListScope.pagedItems(
    state: PageState<T>,
    pager: Pager<T>,
    key: (T) -> Any,
    empty: String,
    item: @Composable (T) -> Unit,
) {
    items(state.items, key = key) { item(it) }
    item(key = "__footer") {
        when {
            state.error != null -> Column(
                Modifier.fillMaxWidth().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(state.error, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedButton(onClick = pager::retry) { Text("Retry") }
            }
            state.loading || (!state.end && state.items.isEmpty()) ->
                Box(Modifier.fillMaxWidth().padding(24.dp), Alignment.Center) {
                    CircularProgressIndicator(Modifier.size(32.dp))
                }
            state.end && state.items.isEmpty() ->
                Text(
                    empty,
                    Modifier.fillMaxWidth().padding(48.dp),
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            else -> Box(Modifier.size(16.dp))
        }
    }
}
