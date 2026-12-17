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


@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AdvancedDownloadSheet(
    initialUrl: String,
    strings: UiStrings,
    onDismiss: () -> Unit,
    onStart: (String, String?, Int?, String?, String?, List<String>?) -> Unit,
) {
    var url by remember { mutableStateOf(initialUrl) }
    var filename by remember { mutableStateOf("") }
    var selectedSegments by remember { mutableStateOf<Int?>(null) }
    var sha256 by remember { mutableStateOf("") }
    var headersJson by remember { mutableStateOf("") }
    var mirrorsText by remember { mutableStateOf("") }
    var showExpert by remember { mutableStateOf(false) }

    val fieldColors = TextFieldDefaults.colors(
        focusedIndicatorColor = Color.Transparent,
        unfocusedIndicatorColor = Color.Transparent,
        focusedContainerColor = ArgonSurfaceVariant,
        unfocusedContainerColor = ArgonSurfaceVariant,
        focusedTextColor = ArgonTextPrimary,
        unfocusedTextColor = ArgonTextPrimary,
        cursorColor = ArgonAccent
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = ArgonSurface,
        contentColor = ArgonTextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(strings.advancedOptions, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                TextField(
                    value = url,
                    onValueChange = { url = it },
                    placeholder = { Text(strings.urlPlaceholder, color = ArgonTextSecondary) },
                    maxLines = 2,
                    trailingIcon = {
                        IconButton(onClick = { url = EngineHolder.cleanUrl(url) }) {
                            Icon(Icons.Default.CleaningServices, contentDescription = strings.cleanLink, tint = ArgonAccent)
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            TextField(
                value = filename,
                onValueChange = { filename = it },
                placeholder = { Text(strings.customFilename, color = ArgonTextSecondary) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )

            Text(strings.segmentsCount, style = MaterialTheme.typography.labelMedium, color = ArgonTextSecondary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(4, 8, 16, 32).forEach { seg ->
                    val selected = selectedSegments == seg
                    Surface(
                        color = if (selected) ArgonSurfaceElevated else ArgonSurfaceVariant,
                        shape = RoundedCornerShape(10.dp),
                        border = if (selected) null else BorderStroke(1.dp, ArgonBorder),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { selectedSegments = if (selected) null else seg }
                    ) {
                        Text(
                            text = seg.toString(),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (selected) ArgonTextPrimary else ArgonTextSecondary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    }
                }
            }

            Surface(
                color = ArgonSurfaceVariant.copy(alpha = 0.6f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { showExpert = !showExpert }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = strings.expertOptionsLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = ArgonTextSecondary,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = if (showExpert) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = null,
                        tint = ArgonTextSecondary
                    )
                }
            }

            if (showExpert) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextField(
                            value = sha256,
                            onValueChange = { sha256 = it },
                            placeholder = { Text(strings.expectedSha256, color = ArgonTextSecondary) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )
                        TextField(
                            value = headersJson,
                            onValueChange = { headersJson = it },
                            placeholder = { Text("{\"Authorization\":\"Bearer ...\"}", color = ArgonTextSecondary) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )
                        TextField(
                            value = mirrorsText,
                            onValueChange = { mirrorsText = it },
                            placeholder = { Text(strings.mirrorsLabel, color = ArgonTextSecondary) },
                            maxLines = 3,
                            shape = RoundedCornerShape(12.dp),
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    border = BorderStroke(1.dp, ArgonBorder),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) { Text(strings.cancel, color = ArgonTextSecondary) }

                Button(
                    enabled = url.isNotBlank(),
                    onClick = {
                        val mirrors = mirrorsText
                            .lines()
                            .map { it.trim() }
                            .filter { it.isNotBlank() }
                            .takeIf { it.isNotEmpty() }
                        onStart(
                            url,
                            filename.takeIf { it.isNotBlank() },
                            selectedSegments,
                            sha256.takeIf { it.isNotBlank() },
                            headersJson.takeIf { it.isNotBlank() },
                            mirrors
                        )
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ArgonAccent,
                        contentColor = ArgonOnAccent,
                        disabledContainerColor = ArgonSurfaceVariant,
                        disabledContentColor = ArgonTextMuted
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) { Text(strings.applyAndDownload, fontWeight = FontWeight.SemiBold) }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
