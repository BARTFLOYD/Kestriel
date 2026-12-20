package com.kestriel.ui

import android.app.PictureInPictureParams
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import com.kestriel.KestrielApp
import com.kestriel.player.PlayerController
import com.kestriel.ui.theme.KestrielTheme
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch

/**
 * Host activity: PiP, share/VIEW intents, edge-to-edge.
 * UI graph lives in [KestrielAppShell].
 */
class MainActivity : ComponentActivity() {
    private var playerController: PlayerController? = null

    /** Soft handoff: VIEW/SEND https → navigate to Browser once NavHost is ready. */
    private val deepLinkRoutes = MutableSharedFlow<Any>(extraBufferCapacity = 1)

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
            KestrielTheme(
                themeMode = settings.theme,
                color60 = settings.color60,
                color30 = settings.color30,
                color10 = settings.color10,
            ) {
                KestrielAppShell(
                    controller = controller,
                    deepLinkRoutes = deepLinkRoutes,
                )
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
