package com.kestriel.ui

import android.app.PictureInPictureParams
import android.os.Build
import android.content.Intent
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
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
import kotlinx.coroutines.launch

/**
 * Primary nav: Library, Browser, Downloads, Vault (4).
 * Playlists + Settings live under More sheet — avoids a crowded 6-tab bar.
 */
class MainActivity : ComponentActivity() {
    private var playerController: PlayerController? = null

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
                // 0 Library, 1 Browser, 2 Downloads, 3 Vault, 4 Playlists, 5 Settings
                var index by rememberSaveable { mutableIntStateOf(0) }
                var moreOpen by remember { mutableStateOf(false) }
                val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
                val space = MaterialTheme.spacing

                val primary = listOf(
                    NavTab(0, "Library", Icons.Default.LibraryMusic),
                    NavTab(1, "Browser", Icons.Default.Language),
                    NavTab(2, "Downloads", Icons.Default.Download),
                    NavTab(3, "Vault", Icons.Default.Lock),
                )
                val moreSelected = index == 4 || index == 5

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    bottomBar = {
                        NavigationBar {
                            primary.forEach { tab ->
                                NavigationBarItem(
                                    selected = index == tab.route,
                                    onClick = { index = tab.route },
                                    icon = { Icon(tab.icon, contentDescription = tab.label) },
                                    label = { Text(tab.label) },
                                )
                            }
                            NavigationBarItem(
                                selected = moreSelected,
                                onClick = { moreOpen = true },
                                icon = { Icon(Icons.Default.MoreHoriz, contentDescription = "More") },
                                label = { Text("More") },
                            )
                        }
                    },
                ) { padding ->
                    val mod = Modifier.padding(padding).fillMaxSize()
                    when (index) {
                        0 -> LibraryScreen(mod, controller)
                        1 -> BrowserScreen(mod)
                        2 -> DownloadsScreen(mod)
                        3 -> VaultScreen(mod, controller)
                        4 -> PlaylistsScreen(mod)
                        else -> SettingsScreen(mod)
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
                                selected = index == 4,
                                onClick = {
                                    index = 4
                                    moreOpen = false
                                },
                            )
                            MoreRow(
                                icon = Icons.Default.Settings,
                                label = "Settings",
                                selected = index == 5,
                                onClick = {
                                    index = 5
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
                    // Stash for browser tab — Settings DataStore history as soft handoff
                    // User opens Browser; URL also pushed to history.
                    kotlinx.coroutines.MainScope().launch {
                        app.container.settings.pushBrowserHistory(url)
                    }
                }
            }
            Intent.ACTION_SEND -> {
                if (intent.type == "text/plain") {
                    val text = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim().orEmpty()
                    if (text.startsWith("https://")) {
                        kotlinx.coroutines.MainScope().launch {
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

    private data class NavTab(val route: Int, val label: String, val icon: ImageVector)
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
