package com.argon.mobile.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.argon.mobile.MediaProbeResult
import com.argon.mobile.ui.UiStrings
import com.argon.mobile.ui.components.ArgonShimmerBlock
import com.argon.mobile.ui.theme.*


@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MediaPickerSheet(
    probe: MediaProbeResult,
    strings: UiStrings,
    selectedTab: MediaTab,
    selectedFormatId: String?,
    onSelectTab: (MediaTab) -> Unit,
    onSelectFormat: (String?) -> Unit,
    onDismiss: () -> Unit,
    onStartDownload: () -> Unit,
) {
    val videos = remember(probe) { probe.formats.filter { it.hasVideo } }
    val audios = remember(probe) { probe.formats.filter { !it.hasVideo && it.hasAudio } }
    val images = remember(probe) { probe.formats.filter { !it.hasVideo && !it.hasAudio } }

    val thumbBitmap by rememberMediaThumbnail(probe.thumbnail)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = ArgonSurface,
        contentColor = ArgonTextPrimary,
        dragHandle = { BottomSheetDefaults.DragHandle(color = ArgonBorderStrong) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 8.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (thumbBitmap != null) {
                    Image(
                        bitmap = thumbBitmap!!,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(width = 88.dp, height = 54.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                } else if (!probe.thumbnail.isNullOrBlank()) {
                    ArgonShimmerBlock(
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.size(width = 88.dp, height = 54.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = probe.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = ArgonTextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    val metaLine = listOfNotNull(
                        probe.platform.uppercase(),
                        probe.uploader,
                        probe.duration?.takeIf { it > 0 }?.let { formatEta(it.toLong()) }
                    ).joinToString(" • ")
                    Text(
                        text = metaLine,
                        style = MaterialTheme.typography.labelSmall,
                        color = ArgonTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (videos.isNotEmpty()) {
                    MediaTabChip(
                        label = "${strings.mediaTabVideo} (${videos.size})",
                        icon = Icons.Default.Videocam,
                        selected = selectedTab == MediaTab.VIDEO,
                        onClick = { onSelectTab(MediaTab.VIDEO) },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (audios.isNotEmpty()) {
                    MediaTabChip(
                        label = "${strings.mediaTabAudio} (${audios.size})",
                        icon = Icons.Default.Audiotrack,
                        selected = selectedTab == MediaTab.AUDIO,
                        onClick = { onSelectTab(MediaTab.AUDIO) },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (images.isNotEmpty()) {
                    MediaTabChip(
                        label = "${strings.mediaTabImage} (${images.size})",
                        icon = Icons.Default.Image,
                        selected = selectedTab == MediaTab.IMAGE,
                        onClick = { onSelectTab(MediaTab.IMAGE) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            val activeFormats = when (selectedTab) {
                MediaTab.VIDEO -> videos
                MediaTab.AUDIO -> audios
                MediaTab.IMAGE -> images
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 280.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (selectedTab != MediaTab.IMAGE) {
                    item {
                        FormatListRow(
                            title = strings.bestQualityAuto,
                            subtitle = if (selectedTab == MediaTab.VIDEO) strings.muxedTag else "M4A / MP3",
                            selected = selectedFormatId == null,
                            onClick = { onSelectFormat(null) }
                        )
                    }
                }
                items(activeFormats, key = { it.id }) { fmt ->
                    val sizePart = fmt.filesize?.takeIf { it > 0 }?.let { " • ${formatBytes(it)}" } ?: ""
                    val tag = when {
                        fmt.hasVideo && fmt.hasAudio -> strings.muxedTag
                        fmt.hasVideo -> strings.videoOnlyTag
                        else -> fmt.ext.uppercase()
                    }
                    FormatListRow(
                        title = "${fmt.resolution} • ${fmt.ext.uppercase()}$sizePart",
                        subtitle = tag,
                        selected = selectedFormatId == fmt.id,
                        onClick = { onSelectFormat(fmt.id) }
                    )
                }
            }

            Button(
                onClick = onStartDownload,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ArgonAccent,
                    contentColor = ArgonOnAccent
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(strings.startDownload, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
internal fun FormatListRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        color = if (selected) ArgonSurfaceElevated else ArgonSurfaceVariant,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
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
            RadioButton(
                selected = selected,
                onClick = onClick,
                colors = RadioButtonDefaults.colors(
                    selectedColor = ArgonAccent,
                    unselectedColor = ArgonTextMuted
                )
            )
        }
    }
}


