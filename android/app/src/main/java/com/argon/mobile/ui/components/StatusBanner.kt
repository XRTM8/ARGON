package com.argon.mobile.ui.components

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Handler
import android.os.Looper
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.argon.mobile.EngineHolder
import com.argon.mobile.ui.theme.ArgonAccent
import com.argon.mobile.ui.theme.ArgonError
import com.argon.mobile.ui.theme.ArgonObsidianBorder
import com.argon.mobile.ui.theme.ArgonObsidianCardBrush
import com.argon.mobile.ui.theme.ArgonSuccess
import com.argon.mobile.ui.theme.ArgonTextPrimary
import com.argon.mobile.ui.theme.ArgonWarning
import com.argon.mobile.ui.theme.argonTintedCardBrush
import kotlinx.coroutines.delay

private enum class ConnectivityPillState { HIDDEN, OFFLINE, RECONNECTED }

@Composable
fun ConnectivityStatusPill(
    isArabic: Boolean,
    retryLabel: String,
    onRetry: () -> Unit = { EngineHolder.onNetworkRestored() },
) {
    val context = LocalContext.current
    var isOnline by remember { mutableStateOf(checkHasInternet(context)) }
    var wasOffline by remember { mutableStateOf(false) }
    var pillState by remember { mutableStateOf(ConnectivityPillState.HIDDEN) }

    DisposableEffect(context) {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        if (cm == null) return@DisposableEffect onDispose {}
        val mainHandler = Handler(Looper.getMainLooper())
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                mainHandler.post { isOnline = true }
            }

            override fun onLost(network: Network) {
                mainHandler.post { isOnline = checkHasInternet(context) }
            }

            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                mainHandler.post { isOnline = hasInternet }
            }
        }
        val registered = runCatching {
            val req = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            cm.registerNetworkCallback(req, callback)
        }.isSuccess
        onDispose {
            mainHandler.removeCallbacksAndMessages(null)
            if (registered) {
                runCatching { cm.unregisterNetworkCallback(callback) }
            }
        }
    }

    LaunchedEffect(isOnline) {
        if (!isOnline) {
            wasOffline = true
            pillState = ConnectivityPillState.OFFLINE
        } else if (wasOffline) {
            wasOffline = false
            pillState = ConnectivityPillState.RECONNECTED
            delay(2200L)
            pillState = ConnectivityPillState.HIDDEN
        }
    }

    AnimatedVisibility(
        visible = pillState != ConnectivityPillState.HIDDEN,
        enter = slideInVertically(tween(220)) { -it / 2 } + fadeIn(tween(180)),
        exit = slideOutVertically(tween(180)) { -it / 2 } + fadeOut(tween(150))
    ) {
        AnimatedContent(
            targetState = pillState,
            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
            label = "connectivityPillContent"
        ) { state ->
            when (state) {
                ConnectivityPillState.OFFLINE -> {
                    Surface(
                        color = Color.Transparent,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, ArgonWarning.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                            .semantics { liveRegion = LiveRegionMode.Polite }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(argonTintedCardBrush(ArgonWarning, 0.08f))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Default.WifiOff,
                                contentDescription = null,
                                tint = ArgonWarning,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (isArabic) "لا يوجد اتصال بالإنترنت" else "No internet connection",
                                style = MaterialTheme.typography.bodySmall,
                                color = ArgonTextPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = onRetry) {
                                Text(retryLabel, color = ArgonWarning)
                            }
                        }
                    }
                }
                ConnectivityPillState.RECONNECTED -> {
                    Surface(
                        color = Color.Transparent,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, ArgonSuccess.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                            .semantics { liveRegion = LiveRegionMode.Polite }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(argonTintedCardBrush(ArgonSuccess, 0.08f))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Default.CloudDone,
                                contentDescription = null,
                                tint = ArgonSuccess,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (isArabic) "تمت استعادة الاتصال" else "Back online",
                                style = MaterialTheme.typography.bodySmall,
                                color = ArgonSuccess
                            )
                        }
                    }
                }
                ConnectivityPillState.HIDDEN -> Unit
            }
        }
    }
}

@Composable
fun StatusBanner(
    text: String,
    isError: Boolean,
    dismissLabel: String,
    onDismiss: () -> Unit,
) {
    if (text.isBlank() || text.trim() == "✓") return
    Surface(
        color = Color.Transparent,
        shape = RoundedCornerShape(14.dp),
        border = if (isError) BorderStroke(1.dp, ArgonError.copy(alpha = 0.35f)) else ArgonObsidianBorder,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .semantics { liveRegion = LiveRegionMode.Polite }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    if (isError) argonTintedCardBrush(ArgonError, 0.06f) else ArgonObsidianCardBrush
                )
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(if (isError) ArgonError else ArgonSuccess)
            )
            Text(
                text = text,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodySmall,
                color = if (isError) ArgonError else ArgonTextPrimary
            )
            TextButton(onClick = onDismiss) {
                Text(dismissLabel, color = ArgonAccent)
            }
        }
    }
}

private fun checkHasInternet(context: Context): Boolean {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
    val network = cm.activeNetwork ?: return false
    val caps = cm.getNetworkCapabilities(network) ?: return false
    return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
}
