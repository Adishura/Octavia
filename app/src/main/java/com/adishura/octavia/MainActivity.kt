package com.adishura.octavia

import android.content.Intent
import android.widget.Toast
import androidx.core.content.IntentCompat
import androidx.compose.runtime.LaunchedEffect
import com.adishura.octavia.ui.screens.PickRepoScreen
import com.adishura.octavia.ui.screens.ReleaseScreen
import com.adishura.octavia.ui.screens.ReleaseEditScreen
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.adishura.octavia.data.GitHub
import com.adishura.octavia.data.TokenStore
import com.adishura.octavia.ui.components.LocalGitHub
import com.adishura.octavia.ui.screens.FileScreen
import com.adishura.octavia.ui.screens.LoginScreen
import com.adishura.octavia.ui.screens.MainScreen
import com.adishura.octavia.ui.screens.RepoScreen
import com.adishura.octavia.ui.screens.UserScreen
import com.adishura.octavia.ui.theme.OctaviaTheme

class MainActivity : ComponentActivity() {
    private val main = Handler(Looper.getMainLooper())
    /** Files handed to Octavia with "Share". Kept until uploaded or cancelled. */
    private val shared = mutableStateOf<List<Uri>>(emptyList())

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        readShare(intent)
    }

    private fun readShare(intent: Intent?) {
        if (intent == null) return
        val uris = when (intent.action) {
            Intent.ACTION_SEND -> listOfNotNull(IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java))
            Intent.ACTION_SEND_MULTIPLE ->
                IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java).orEmpty()
            else -> return
        }.ifEmpty {
            intent.clipData?.let { c -> (0 until c.itemCount).mapNotNull { c.getItemAt(it).uri } }.orEmpty()
        }
        if (uris.isEmpty()) {
            Toast.makeText(this, "Octavia can upload files, not text", Toast.LENGTH_SHORT).show()
            return
        }
        shared.value = uris.distinct()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val store = TokenStore(this)
        val crash = CrashLog.read(this)
        if (savedInstanceState == null) readShare(intent)

        setContent {
            OctaviaTheme {
                Surface {
                    var token by remember { mutableStateOf(store.token) }
                    var expired by remember { mutableStateOf(false) }
                    var crashText by remember { mutableStateOf(crash) }
                    val current = token

                    if (current == null) {
                        LoginScreen(expired = expired) { store.token = it; token = it; expired = false }
                    } else {
                        val gh = remember(current) {
                            GitHub(current, cacheDir) {
                                // Called from a network thread: switch to the main thread.
                                main.post {
                                    if (token == current) {
                                        GitHub.clearCache()
                                        store.token = null; token = null; expired = true
                                    }
                                }
                            }
                        }
                        CompositionLocalProvider(LocalGitHub provides gh) {
                            Box(Modifier.fillMaxSize()) {
                                OctaviaNav(
                                    token = current,
                                    shared = shared.value,
                                    clearShared = { shared.value = emptyList() },
                                ) { GitHub.clearCache(); store.token = null; token = null }
                                OfflinePill(gh, Modifier.align(Alignment.BottomCenter))
                            }
                        }
                    }

                    crashText?.let { text ->
                        CrashDialog(text) { CrashLog.clear(this@MainActivity); crashText = null }
                    }
                }
            }
        }
    }
}

@Composable
private fun OfflinePill(gh: GitHub, modifier: Modifier) {
    val offline by gh.offline.collectAsState()
    AnimatedVisibility(
        visible = offline,
        enter = slideInVertically { it } + fadeIn(),
        exit = slideOutVertically { it } + fadeOut(),
        modifier = modifier.navigationBarsPadding().padding(bottom = 92.dp),
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.inverseSurface,
            contentColor = MaterialTheme.colorScheme.inverseOnSurface,
            shadowElevation = 3.dp,
        ) {
            Text(
                "Offline · showing saved data",
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            )
        }
    }
}

@Composable
private fun CrashDialog(text: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Octavia crashed last time") },
        text = {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.heightIn(max = 360.dp),
            ) {
                Text(
                    text,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .horizontalScroll(rememberScrollState())
                        .padding(12.dp),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "Octavia crash report")
                    putExtra(Intent.EXTRA_TEXT, text)
                }
                runCatching { context.startActivity(Intent.createChooser(send, "Share crash report")) }
                onDismiss()
            }) { Text("Share") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Dismiss") } },
    )
}

@Composable
private fun OctaviaNav(
    token: String,
    shared: List<Uri>,
    clearShared: () -> Unit,
    onSignOut: () -> Unit,
) {
    val nav = rememberNavController()
    // A share arrived: ask which repository it goes to.
    LaunchedEffect(shared) {
        if (shared.isNotEmpty()) nav.navigate("pick") { launchSingleTop = true }
    }
    val e: (String) -> String = { Uri.encode(it) }
    fun repo(owner: String, name: String) = nav.navigate("repo/${e(owner)}/${e(name)}")
    fun user(login: String) = nav.navigate("user/${e(login)}")
    // Ignore a second back tap while the first pop is animating (avoids an empty back stack).
    fun back() { if (nav.previousBackStackEntry != null) nav.popBackStack() }

    NavHost(
        navController = nav,
        startDestination = "main",
        enterTransition = { slideInHorizontally { it / 4 } + fadeIn() },
        exitTransition = { fadeOut() },
        popEnterTransition = { fadeIn() },
        popExitTransition = { slideOutHorizontally { it / 4 } + fadeOut() },
    ) {
        composable("main") {
            MainScreen(
                onRepo = { repo(it.owner.login, it.name) },
                onRepoName = ::repo,
                onUser = ::user,
                onSignOut = onSignOut,
            )
        }
        composable("pick") {
            PickRepoScreen(
                count = shared.size,
                onPick = { r -> nav.navigate("repo/${e(r.owner.login)}/${e(r.name)}?share=true") },
                onCancel = { clearShared(); back() },
            )
        }
        composable(
            "repo/{owner}/{name}?share={share}",
            arguments = listOf(navArgument("share") { type = NavType.BoolType; defaultValue = false }),
        ) { b ->
            val owner = b.arguments?.getString("owner").orEmpty()
            val name = b.arguments?.getString("name").orEmpty()
            val sharing = b.arguments?.getBoolean("share") == true
            RepoScreen(
                owner, name,
                shared = if (sharing) shared else emptyList(),
                onSharedDone = clearShared,
                onRelease = { id -> nav.navigate("release/${e(owner)}/${e(name)}/$id") },
                onNewRelease = { nav.navigate("releaseEdit/${e(owner)}/${e(name)}") },
                onBack = ::back,
                onUser = ::user,
                onFile = { r, item ->
                    nav.navigate("file/${e(r.owner.login)}/${e(r.name)}/${e(r.defaultBranch)}?path=${e(item.path)}&size=${item.size}")
                },
            )
        }
        composable(
            "file/{owner}/{name}/{branch}?path={path}&size={size}",
            arguments = listOf(
                navArgument("path") { type = NavType.StringType; defaultValue = "" },
                navArgument("size") { type = NavType.LongType; defaultValue = 0L },
            ),
        ) { b ->
            val a = b.arguments
            FileScreen(
                owner = a?.getString("owner").orEmpty(),
                name = a?.getString("name").orEmpty(),
                branch = a?.getString("branch").orEmpty(),
                path = a?.getString("path").orEmpty(),
                size = a?.getLong("size") ?: 0L,
                token = token,
                onBack = ::back,
            )
        }
        composable(
            "release/{owner}/{name}/{id}",
            arguments = listOf(navArgument("id") { type = NavType.LongType }),
        ) { b ->
            val owner = b.arguments?.getString("owner").orEmpty()
            val name = b.arguments?.getString("name").orEmpty()
            ReleaseScreen(
                owner, name, b.arguments?.getLong("id") ?: 0L,
                onBack = ::back,
                onEdit = { id -> nav.navigate("releaseEdit/${e(owner)}/${e(name)}?id=$id") },
            )
        }
        composable(
            "releaseEdit/{owner}/{name}?id={id}",
            arguments = listOf(navArgument("id") { type = NavType.LongType; defaultValue = -1L }),
        ) { b ->
            val owner = b.arguments?.getString("owner").orEmpty()
            val name = b.arguments?.getString("name").orEmpty()
            val id = b.arguments?.getLong("id")?.takeIf { it > 0 }
            ReleaseEditScreen(
                owner, name, id,
                onBack = ::back,
                onSaved = { newId, created ->
                    if (created) {
                        // New draft: go straight to its page so files can be attached.
                        nav.navigate("release/${e(owner)}/${e(name)}/$newId") {
                            popUpTo("releaseEdit/{owner}/{name}?id={id}") { inclusive = true }
                        }
                    } else back()
                },
            )
        }
        composable("user/{login}") { b ->
            UserScreen(
                login = b.arguments?.getString("login").orEmpty(),
                onBack = ::back,
                onRepo = { repo(it.owner.login, it.name) },
            )
        }
    }
}
