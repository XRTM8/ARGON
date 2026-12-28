package com.argon.mobile.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.argon.mobile.MediaFormatItem
import com.argon.mobile.MediaProbeResult
import com.argon.mobile.ui.theme.*
import org.json.JSONObject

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
