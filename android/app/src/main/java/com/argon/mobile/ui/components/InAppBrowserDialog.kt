package com.argon.mobile.ui.components

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.CookieManager
import android.webkit.URLUtil
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.argon.mobile.ui.UiStrings
import com.argon.mobile.ui.theme.*
import org.json.JSONObject

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun InAppBrowserDialog(
    initialUrl: String,
    strings: UiStrings,
    onDismiss: () -> Unit,
    onCaptureDownload: (url: String, filename: String?, headersJson: String?) -> Unit,
) {
    val focusManager = LocalFocusManager.current
    val view = LocalView.current
    val normalizedInitial = remember(initialUrl) {
        val trimmed = initialUrl.trim()
        when {
            trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true) -> trimmed
            trimmed.isNotBlank() && trimmed.contains(".") -> "https://$trimmed"
            else -> "https://www.google.com"
        }
    }
    var addressText by remember { mutableStateOf(normalizedInitial) }
    var loadProgress by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(true) }
    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    fun navigateTo(raw: String) {
        focusManager.clearFocus()
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return
        val target = when {
            trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true) -> trimmed
            trimmed.contains(".") && !trimmed.contains(" ") -> "https://$trimmed"
            else -> "https://www.google.com/search?q=${android.net.Uri.encode(trimmed)}"
        }
        addressText = target
        webViewRef?.loadUrl(target)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = ArgonBackground,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            BackHandler(enabled = canGoBack) {
                webViewRef?.goBack()
            }
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ArgonSurface)
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = strings.cancel, tint = ArgonTextPrimary)
                    }
                    IconButton(
                        enabled = canGoBack,
                        onClick = { webViewRef?.goBack() }
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = null,
                            tint = if (canGoBack) ArgonTextPrimary else ArgonTextMuted
                        )
                    }
                    IconButton(
                        enabled = canGoForward,
                        onClick = { webViewRef?.goForward() }
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            tint = if (canGoForward) ArgonTextPrimary else ArgonTextMuted
                        )
                    }
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        TextField(
                            value = addressText,
                            onValueChange = { addressText = it },
                            placeholder = { Text(strings.inAppBrowserUrlHint, color = ArgonTextSecondary) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                            keyboardActions = KeyboardActions(onGo = { navigateTo(addressText) }),
                            trailingIcon = if (addressText.isNotEmpty()) {
                                {
                                    IconButton(
                                        onClick = { addressText = "" },
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(Icons.Default.Close, contentDescription = strings.clearInput, tint = ArgonTextSecondary, modifier = Modifier.size(16.dp))
                                    }
                                }
                            } else null,
                            shape = RoundedCornerShape(10.dp),
                            colors = TextFieldDefaults.colors(
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent,
                                focusedContainerColor = ArgonSurfaceVariant,
                                unfocusedContainerColor = ArgonSurfaceVariant,
                                focusedTextColor = ArgonTextPrimary,
                                unfocusedTextColor = ArgonTextPrimary,
                                cursorColor = ArgonAccent
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    IconButton(onClick = { webViewRef?.reload() }) {
                        Icon(Icons.Default.Refresh, contentDescription = null, tint = ArgonTextSecondary)
                    }
                }

                if (isLoading) {
                    LinearProgressIndicator(
                        progress = { (loadProgress / 100f).coerceIn(0f, 1f) },
                        color = ArgonAccent,
                        trackColor = ArgonSurfaceVariant,
                        modifier = Modifier.fillMaxWidth().height(2.dp)
                    )
                }

                AndroidView(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.allowFileAccess = false
                            settings.allowContentAccess = false
                            settings.useWideViewPort = true
                            settings.loadWithOverviewMode = true
                            settings.builtInZoomControls = true
                            settings.displayZoomControls = false

                            val cm = CookieManager.getInstance()
                            cm.setAcceptCookie(true)
                            cm.setAcceptThirdPartyCookies(this, true)

                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?
                                ): Boolean {
                                    val scheme = request?.url?.scheme?.lowercase() ?: return true
                                    return scheme != "http" && scheme != "https"
                                }

                                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                    isLoading = true
                                    canGoBack = view?.canGoBack() == true
                                    canGoForward = view?.canGoForward() == true
                                    if (!url.isNullOrBlank()) addressText = url
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    isLoading = false
                                    canGoBack = view?.canGoBack() == true
                                    canGoForward = view?.canGoForward() == true
                                    if (!url.isNullOrBlank()) addressText = url
                                }
                            }

                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    loadProgress = newProgress
                                    isLoading = newProgress < 100
                                }
                            }

                            setDownloadListener { downloadUrl, userAgent, contentDisposition, mimetype, _ ->
                                val lower = downloadUrl.trim().lowercase()
                                if (!lower.startsWith("http://") && !lower.startsWith("https://")) return@setDownloadListener
                                val guessedName = URLUtil.guessFileName(downloadUrl, contentDisposition, mimetype)
                                    ?.takeIf { it.isNotBlank() && it != "downloadfile.bin" }
                                val cookie = CookieManager.getInstance().getCookie(downloadUrl)
                                val headers = JSONObject().apply {
                                    if (!userAgent.isNullOrBlank()) put("User-Agent", userAgent)
                                    if (!cookie.isNullOrBlank()) put("Cookie", cookie)
                                    val ref = url
                                    if (!ref.isNullOrBlank()) put("Referer", ref)
                                }
                                view.performCrispTick()
                                onCaptureDownload(downloadUrl, guessedName, headers.toString())
                            }

                            loadUrl(normalizedInitial)
                            webViewRef = this
                        }
                    }
                )
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.stopLoading()
            webViewRef?.destroy()
            webViewRef = null
        }
    }
}
