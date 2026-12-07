package com.adishura.octavia.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.style.TextAlign
import android.content.ClipData
import android.content.ClipboardManager
import android.widget.Toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.decode.SvgDecoder
import coil.request.ImageRequest
import com.adishura.octavia.R
import com.adishura.octavia.ui.components.EmptyView
import com.adishura.octavia.ui.components.HtmlView
import com.adishura.octavia.ui.components.LoadView
import com.adishura.octavia.ui.components.LocalGitHub
import com.adishura.octavia.ui.components.openUrl
import com.adishura.octavia.ui.components.rememberLoad
import com.adishura.octavia.ui.components.Load

private val IMAGES = setOf("png", "jpg", "jpeg", "gif", "webp", "bmp", "ico", "svg")
private val MARKDOWN = setOf("md", "markdown", "mdx")
private const val MAX_TEXT = 1_000_000L

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FileScreen(
    owner: String,
    name: String,
    branch: String,
    path: String,
    size: Long,
    token: String,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val fileName = path.substringAfterLast('/')
    val ext = fileName.substringAfterLast('.', "").lowercase()
    val webUrl = "https://github.com/$owner/$name/blob/$branch/$path"

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(fileName, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            "$owner/$name · ${size(size)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                actions = {
                    IconButton(onClick = { openUrl(context, webUrl) }) {
                        Icon(painterResource(R.drawable.ic_open_in_new), "Open on GitHub")
                    }
                },
            )
        },
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(pad)) {
            when {
                ext in IMAGES -> ImageFile(owner, name, path, token, ext == "svg")
                size > MAX_TEXT -> EmptyView("This file is too large to preview.\nOpen it on GitHub instead.")
                ext in MARKDOWN -> MarkdownFile(owner, name, branch, path)
                else -> TextFile(owner, name, path)
            }
        }
    }
}

@Composable
private fun ImageFile(owner: String, name: String, path: String, token: String, svg: Boolean) {
    val context = LocalContext.current
    val request = remember(path) {
        ImageRequest.Builder(context)
            .data("https://api.github.com/repos/$owner/$name/contents/${path.split('/').joinToString("/") { android.net.Uri.encode(it) }}")
            .addHeader("Authorization", "Bearer $token")
            .addHeader("Accept", "application/vnd.github.raw+json")
            .apply { if (svg) decoderFactory(SvgDecoder.Factory()) }
            .build()
    }
    Box(Modifier.fillMaxSize().padding(16.dp), Alignment.Center) {
        AsyncImage(model = request, contentDescription = path, modifier = Modifier.fillMaxSize())
    }
}

@Composable
private fun MarkdownFile(owner: String, name: String, branch: String, path: String) {
    val gh = LocalGitHub.current
    val html = rememberLoad("markdown", path) {
        gh.renderMarkdown(gh.rawFile(owner, name, path), "$owner/$name")
    }
    val dir = path.substringBeforeLast('/', "")
    LoadView(html) {
        HtmlView(
            it,
            baseUrl = "https://raw.githubusercontent.com/$owner/$name/$branch/" + if (dir.isEmpty()) "" else "$dir/",
            modifier = Modifier.fillMaxSize(),
        )
    }
}

private const val MAX_LINE = 2_000
private const val MAX_COPY = 400_000

@Composable
private fun TextFile(owner: String, name: String, path: String) {
    val gh = LocalGitHub.current
    val context = LocalContext.current
    val text = rememberLoad("text", path) { gh.rawFile(owner, name, path) }
    val style = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 13.sp, lineHeight = 19.sp)
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    LoadView(text) { content ->
        if (content.contains('\u0000')) {
            EmptyView("Binary file. Open it on GitHub to download.")
            return@LoadView
        }
        // Split once, off the main thread, and clip very long lines (e.g. minified JS).
        val lines = rememberLoad("lines", path, content.length) {
            withContext(Dispatchers.Default) {
                content.removeSuffix("\n").split('\n').map { l ->
                    val t = l.replace("\t", "    ")
                    if (t.length > MAX_LINE) t.take(MAX_LINE) + " …" else t
                }
            }
        }
        val ready = (lines as? Load.Done)?.value ?: return@LoadView
        val longest = remember(ready) { ready.maxOfOrNull { it.length } ?: 0 }
        val charW = remember { measurer.measure("M", style).size.width }
        val width = with(density) { (charW * (longest + 2)).toDp() }.coerceIn(200.dp, 16000.dp)
        val gutter = with(density) { (charW * (ready.size.toString().length + 2)).toDp() }

        Box(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().horizontalScroll(rememberScrollState())) {
                LazyColumn(Modifier.width(gutter + width)) {
                    itemsIndexed(ready) { i, line ->
                        Row {
                            Text(
                                (i + 1).toString(),
                                style = style,
                                color = MaterialTheme.colorScheme.outline,
                                textAlign = TextAlign.End,
                                modifier = Modifier
                                    .width(gutter)
                                    .background(MaterialTheme.colorScheme.surfaceContainer)
                                    .padding(end = 8.dp),
                            )
                            Text(line, style = style, softWrap = false, maxLines = 1, modifier = Modifier.padding(start = 10.dp))
                        }
                    }
                }
            }
            ExtendedFloatingActionButton(
                onClick = {
                    val msg = if (content.length > MAX_COPY) {
                        "File is too large to copy"
                    } else {
                        runCatching {
                            val cm = context.getSystemService(ClipboardManager::class.java)
                            cm.setPrimaryClip(ClipData.newPlainText(path, content))
                            "Copied"
                        }.getOrDefault("Couldn't copy")
                    }
                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                },
                icon = { Icon(painterResource(R.drawable.ic_copy), null) },
                text = { Text("Copy") },
                modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
            )
        }
    }
}
