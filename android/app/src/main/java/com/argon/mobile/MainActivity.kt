package com.argon.mobile

import android.content.ClipboardManager
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.argon.mobile.ui.AppLang
import com.argon.mobile.ui.components.ArgonAppShell
import com.argon.mobile.ui.theme.ArgonTheme

class MainActivity : ComponentActivity() {
    private var shortcutEvent by mutableStateOf<Pair<Long, String>?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntent(intent)
        setContent {
            val state by EngineHolder.uiState.collectAsStateWithLifecycle()
            LaunchedEffect(state.isDarkTheme) {
                val style = if (state.isDarkTheme) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            val direction = if (state.lang == AppLang.AR) LayoutDirection.Rtl else LayoutDirection.Ltr
            CompositionLocalProvider(LocalLayoutDirection provides direction) {
                ArgonTheme(isDark = state.isDarkTheme) {
                    ArgonAppShell(state = state, shortcutEvent = shortcutEvent)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        intent ?: return
        when (intent.action) {
            ACTION_PASTE_DOWNLOAD -> {
                val cm = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
                val clip = cm.primaryClip?.takeIf { it.itemCount > 0 }
                    ?.getItemAt(0)?.text?.toString()?.trim()
                if (!clip.isNullOrBlank()) {
                    extractAllowedUrl(clip)?.let { EngineHolder.setPendingSharedUrl(it) }
                }
                shortcutEvent = System.currentTimeMillis() to ACTION_PASTE_DOWNLOAD
            }
            ACTION_OPEN_FLOW -> {
                shortcutEvent = System.currentTimeMillis() to ACTION_OPEN_FLOW
            }
            Intent.ACTION_SEND -> {
                val text = intent.getStringExtra(Intent.EXTRA_TEXT)
                if (!text.isNullOrBlank()) {
                    extractAllowedUrl(text)?.let {
                        EngineHolder.setPendingSharedUrl(it)
                        return
                    }
                }
                @Suppress("DEPRECATION")
                val streamUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                }
                if (streamUri != null) {
                    EngineHolder.setPendingSharedFiles(listOf(streamUri))
                }
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                @Suppress("DEPRECATION")
                val uris = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM)
                }
                if (!uris.isNullOrEmpty()) {
                    EngineHolder.setPendingSharedFiles(uris)
                }
            }
        }
    }

    private fun extractAllowedUrl(raw: String): String? {
        val trimmed = raw.trim()
        Regex("""magnet:\?\S+""", RegexOption.IGNORE_CASE).find(trimmed)?.let {
            return it.value
        }
        Regex("""https?://\S+""", RegexOption.IGNORE_CASE).find(trimmed)?.let {
            return it.value.trimEnd('.', ',', ';', ')', ']')
        }
        return null
    }

    companion object {
        const val ACTION_PASTE_DOWNLOAD = "com.argon.mobile.ACTION_PASTE_DOWNLOAD"
        const val ACTION_OPEN_FLOW = "com.argon.mobile.ACTION_OPEN_FLOW"
    }
}
