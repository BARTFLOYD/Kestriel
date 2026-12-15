package com.kestriel.ui

import android.app.PictureInPictureParams
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.kestriel.KestrielApp
import com.kestriel.player.PlayerController
import com.kestriel.ui.screens.BrowserScreen
import com.kestriel.ui.screens.DownloadsScreen
import com.kestriel.ui.screens.LibraryScreen
import com.kestriel.ui.screens.PlaylistsScreen
import com.kestriel.ui.screens.SettingsScreen
import com.kestriel.ui.screens.VaultScreen
import com.kestriel.ui.theme.KestrielTheme
import com.kestriel.ui.theme.spacing
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch

/**
 * Primary nav: Library, Browser, Downloads, Vault (4).
 * Playlists + Settings live under More sheet — avoids a crowded 6-tab bar.
 * Graph is Navigation Compose [NavHost] with [KestrielRoutes].
 */
class MainActivity : ComponentActivity() {
    private var playerController: PlayerController? = null

    /** Soft handoff: VIEW/SEND https → navigate to Browser once NavHost is ready. */
    private val deepLinkRoutes = MutableSharedFlow<Any>(extraBufferCapacity = 1)

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val controller = PlayerController(this)
        playerController = controller
        handleIncomingIntent(intent)
        setContent {
            val app = LocalContext.current.applicationContext as KestrielApp
            val settings by app.container.settings.settings.collectAsState(
                initial = com.kestriel.data.settings.AppSettings(),
            )
            KestrielTheme(themeMode = settings.theme) {
                val navController = rememberNavController()
                val backStackEntry by navController.currentBackStackEntryAsState()
                var moreOpen by remember { mutableStateOf(false) }
                val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
                val space = MaterialTheme.spacing

                // Deep-link / share: jump to Browser (cold start + onNewIntent).
                LaunchedEffect(navController) {
                    deepLinkRoutes.collect { route ->
                        when (route) {
                            is KestrielRoutes.Browser -> navController.navigate(route) {
                                launchSingleTop = true
                            }
                            is KestrielRoutes.Library -> navController.navigate(route) {
                                launchSingleTop = true
                            }
                            is KestrielRoutes.Downloads -> navController.navigate(route) {
                                launchSingleTop = true
                            }
                            is KestrielRoutes.Vault -> navController.navigate(route) {
                                launchSingleTop = true
                            }
                            is KestrielRoutes.Playlists -> navController.navigate(route) {
                                launchSingleTop = true
                            }
                            is KestrielRoutes.Settings -> navController.navigate(route) {
                                launchSingleTop = true
                            }
                        }
                    }
                }

                fun navigatePrimary(route: Any) {
                    when (route) {
                        is KestrielRoutes.Library -> navController.navigate(route) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                        is KestrielRoutes.Browser -> navController.navigate(route) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                        is KestrielRoutes.Downloads -> navController.navigate(route) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                        is KestrielRoutes.Vault -> navController.navigate(route) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                        is KestrielRoutes.Playlists -> navController.navigate(route) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                        is KestrielRoutes.Settings -> navController.navigate(route) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                }

                val primary = listOf(
                    Triple(KestrielRoutes.Library, "Library", Icons.Default.LibraryMusic),
                    Triple(KestrielRoutes.Browser, "Browser", Icons.Default.Language),
                    Triple(KestrielRoutes.Downloads, "Downloads", Icons.Default.Download),
                    Triple(KestrielRoutes.Vault, "Vault", Icons.Default.Lock),
                )

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    bottomBar = {
                        NavigationBar {
                            primary.forEach { (route, label, icon) ->
                                NavigationBarItem(
                                    selected = KestrielRoutes.matches(backStackEntry?.destination, route),
                                    onClick = { navigatePrimary(route) },
                                    icon = { Icon(icon, contentDescription = label) },
                                    label = { Text(label) },
                                )
                            }
                            NavigationBarItem(
                                selected = KestrielRoutes.isMore(backStackEntry?.destination),
                                onClick = { moreOpen = true },
                                icon = { Icon(Icons.Default.MoreHoriz, contentDescription = "More") },
                                label = { Text("More") },
                            )
                        }
                    },
                ) { padding ->
                    NavHost(
                        navController = navController,
                        startDestination = KestrielRoutes.Library,
                        modifier = Modifier
                            .padding(padding)
                            .fillMaxSize(),
                    ) {
                        composable<KestrielRoutes.Library> {
                            LibraryScreen(Modifier.fillMaxSize(), controller)
                        }
                        composable<KestrielRoutes.Browser> {
                            BrowserScreen(Modifier.fillMaxSize())
                        }
                        composable<KestrielRoutes.Downloads> {
                            DownloadsScreen(Modifier.fillMaxSize())
                        }
                        composable<KestrielRoutes.Vault> {
                            VaultScreen(Modifier.fillMaxSize(), controller)
                        }
                        composable<KestrielRoutes.Playlists> {
                            PlaylistsScreen(Modifier.fillMaxSize())
                        }
                        composable<KestrielRoutes.Settings> {
                            SettingsScreen(Modifier.fillMaxSize())
                        }
                    }
                }

                if (moreOpen) {
                    ModalBottomSheet(
                        onDismissRequest = { moreOpen = false },
                        sheetState = sheetState,
                    ) {
                        Column(Modifier.padding(space.screen)) {
                            Text(
                                "More",
                                style = MaterialTheme.typography.titleLarge,
                                modifier = Modifier.padding(bottom = space.sm),
                            )
                            MoreRow(
                                icon = Icons.Default.Folder,
                                label = "Playlists",
                                selected = KestrielRoutes.matches(
                                    backStackEntry?.destination,
                                    KestrielRoutes.Playlists,
                                ),
                                onClick = {
                                    navigatePrimary(KestrielRoutes.Playlists)
                                    moreOpen = false
                                },
                            )
                            MoreRow(
                                icon = Icons.Default.Settings,
                                label = "Settings",
                                selected = KestrielRoutes.matches(
                                    backStackEntry?.destination,
                                    KestrielRoutes.Settings,
                                ),
                                onClick = {
                                    navigatePrimary(KestrielRoutes.Settings)
                                    moreOpen = false
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        val app = application as? com.kestriel.KestrielApp ?: return
        when (intent.action) {
            Intent.ACTION_VIEW -> {
                val url = intent.dataString ?: return
                if (url.startsWith("https://")) {
                    deepLinkRoutes.tryEmit(KestrielRoutes.Browser)
                    MainScope().launch {
                        app.container.settings.pushBrowserHistory(url)
                    }
                }
            }
            Intent.ACTION_SEND -> {
                if (intent.type == "text/plain") {
                    val text = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim().orEmpty()
                    if (text.startsWith("https://")) {
                        deepLinkRoutes.tryEmit(KestrielRoutes.Browser)
                        MainScope().launch {
                            app.container.settings.pushBrowserHistory(text)
                        }
                    }
                }
            }
        }
    }

    fun enterPip() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val params = PictureInPictureParams.Builder()
                .setAspectRatio(Rational(16, 9))
                .build()
            enterPictureInPictureMode(params)
        }
    }

    override fun onDestroy() {
        playerController?.release()
        playerController = null
        super.onDestroy()
    }
}

@Composable
private fun MoreRow(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val space = MaterialTheme.spacing
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = space.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurface,
        )
        Text(
            label,
            style = MaterialTheme.typography.titleMedium,
            color = if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(start = space.sm),
        )
    }
}
