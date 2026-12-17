package com.argon.mobile.ui.screens

import android.content.ClipboardManager
import android.content.Context
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.argon.mobile.DownloadItem
import com.argon.mobile.EngineHolder
import com.argon.mobile.MediaFormatItem
import com.argon.mobile.MediaProbeResult
import com.argon.mobile.ui.UiStrings
import com.argon.mobile.ui.components.InAppBrowserDialog
import com.argon.mobile.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL


@Composable
internal fun MediaPickerPanel(
    probe: MediaProbeResult,
    strings: UiStrings,
    selectedTab: MediaTab,
    selectedFormatId: String?,
    onSelectTab: (MediaTab) -> Unit,
    onSelectFormat: (String?) -> Unit,
) {
    val videos = remember(probe) { probe.formats.filter { it.hasVideo } }
    val audios = remember(probe) { probe.formats.filter { !it.hasVideo && it.hasAudio } }
    val images = remember(probe) { probe.formats.filter { !it.hasVideo && !it.hasAudio } }

    val thumbBitmap by produceState<ImageBitmap?>(initialValue = probe.thumbnail?.let { thumbnailCache.get(it) }, key1 = probe.thumbnail) {
        val url = probe.thumbnail ?: return@produceState
        thumbnailCache.get(url)?.let {
            value = it
            return@produceState
        }
        value = withContext(Dispatchers.IO) {
            runCatching {
                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 5000
                    readTimeout = 5000
                    setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/133.0.0.0 Mobile Safari/537.36")
                }
                val bytes = conn.inputStream.use { it.readBytes() }
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                var sample = 1
                while (bounds.outWidth / sample > 480 || bounds.outHeight / sample > 480) {
                    sample *= 2
                }
                val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)?.asImageBitmap()?.also { bmp ->
                    thumbnailCache.put(url, bmp)
                }
            }.getOrNull()
        }
    }

    Surface(
        color = ArgonSurfaceVariant,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, ArgonBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (thumbBitmap != null) {
                    Image(
                        bitmap = thumbBitmap!!,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(width = 72.dp, height = 46.dp)
                            .clip(RoundedCornerShape(8.dp))
                    )
                    Spacer(Modifier.width(10.dp))
                }
                Text(
                    text = probe.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = ArgonTextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Surface(
                    color = ArgonSurface,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, ArgonBorder)
                ) {
                    Text(
                        text = probe.platform.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = ArgonPrimary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            val metaLine = listOfNotNull(
                probe.uploader,
                probe.duration?.takeIf { it > 0 }?.let { formatEta(it.toLong()) }
            ).joinToString(" • ")
            if (metaLine.isNotBlank()) {
                Text(
                    text = metaLine,
                    style = MaterialTheme.typography.labelSmall,
                    color = ArgonTextSecondary
                )
            }

            // Media Type Tabs: Video / Audio / Image
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (videos.isNotEmpty()) {
                    MediaTabChip(
                        label = "${strings.mediaTabVideo} (${videos.size})",
                        icon = Icons.Default.Videocam,
                        selected = selectedTab == MediaTab.VIDEO,
                        onClick = { onSelectTab(MediaTab.VIDEO) }
                    )
                }
                if (audios.isNotEmpty()) {
                    MediaTabChip(
                        label = "${strings.mediaTabAudio} (${audios.size})",
                        icon = Icons.Default.Audiotrack,
                        selected = selectedTab == MediaTab.AUDIO,
                        onClick = { onSelectTab(MediaTab.AUDIO) }
                    )
                }
                if (images.isNotEmpty()) {
                    MediaTabChip(
                        label = "${strings.mediaTabImage} (${images.size})",
                        icon = Icons.Default.Image,
                        selected = selectedTab == MediaTab.IMAGE,
                        onClick = { onSelectTab(MediaTab.IMAGE) }
                    )
                }
            }

            val activeFormats = when (selectedTab) {
                MediaTab.VIDEO -> videos
                MediaTab.AUDIO -> audios
                MediaTab.IMAGE -> images
            }

            if (activeFormats.isNotEmpty()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    if (selectedTab != MediaTab.IMAGE) {
                        FormatChip(
                            title = strings.bestQualityAuto,
                            subtitle = if (selectedTab == MediaTab.VIDEO) strings.muxedTag else "M4A / MP3",
                            selected = selectedFormatId == null,
                            onClick = { onSelectFormat(null) }
                        )
                    }
                    activeFormats.forEach { fmt ->
                        val sizePart = fmt.filesize?.takeIf { it > 0 }?.let { " • ${formatBytes(it)}" } ?: ""
                        val tag = when {
                            fmt.hasVideo && fmt.hasAudio -> strings.muxedTag
                            fmt.hasVideo -> strings.videoOnlyTag
                            else -> fmt.ext.uppercase()
                        }
                        FormatChip(
                            title = "${fmt.resolution} (${fmt.ext.uppercase()})$sizePart",
                            subtitle = tag,
                            selected = selectedFormatId == fmt.id,
                            onClick = { onSelectFormat(fmt.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun MediaTabChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = if (selected) ArgonSurfaceElevated else ArgonSurfaceVariant,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) ArgonAccent else ArgonTextSecondary,
                modifier = Modifier.size(15.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (selected) ArgonTextPrimary else ArgonTextSecondary
            )
        }
    }
}

@Composable
internal fun FormatChip(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        color = if (selected) ArgonSurfaceElevated else ArgonSurface,
        shape = RoundedCornerShape(12.dp),
        border = if (selected) BorderStroke(1.dp, ArgonAccent.copy(alpha = 0.6f)) else BorderStroke(1.dp, ArgonBorder),
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = ArgonTextPrimary
                )
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) ArgonAccent else ArgonTextSecondary
            )
        }
    }
}

internal fun buildMediaInfoJson(
    probe: MediaProbeResult?,
    tab: MediaTab,
    selectedFormatId: String?,
): String? {
    if (probe == null) return null
    val isAudio = tab == MediaTab.AUDIO
    val chosen: MediaFormatItem? = when {
        selectedFormatId != null -> probe.formats.find { it.id == selectedFormatId }
        isAudio -> probe.formats.filter { !it.hasVideo && it.hasAudio }
            .maxByOrNull { it.filesize ?: 0L }
        tab == MediaTab.IMAGE -> probe.formats.firstOrNull { !it.hasVideo && !it.hasAudio }
        else -> {
            probe.formats.filter { it.hasVideo && it.hasAudio }
                .maxByOrNull { it.filesize ?: 0L }
                ?: probe.formats.filter { it.hasVideo }.maxByOrNull { it.filesize ?: 0L }
        }
    }
    return JSONObject().apply {
        put("title", probe.title)
        probe.uploader?.let { put("author", it) }
        probe.thumbnail?.let { put("thumbnail", it) }
        put("platform", probe.platform)
        probe.duration?.let { put("duration", it) }
        put("isAudioOnly", isAudio)
        chosen?.let {
            put("selectedFormatId", it.id)
            put("quality", it.resolution)
        }
    }.toString()
}
