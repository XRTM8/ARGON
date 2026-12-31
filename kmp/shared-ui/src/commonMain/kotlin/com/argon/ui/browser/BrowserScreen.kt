package com.argon.ui.browser

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.argon.core.i18n.ArgonStrings
import com.argon.ui.components.ArgonLtrText
import com.argon.ui.theme.ArgonBorder
import com.argon.ui.theme.ArgonDanger
import com.argon.ui.theme.ArgonInput
import com.argon.ui.theme.ArgonMuted
import com.argon.ui.theme.ArgonOnPrimary
import com.argon.ui.theme.ArgonPanel
import com.argon.ui.theme.ArgonPrimary
import com.argon.ui.theme.ArgonSubtle
import com.argon.ui.theme.ArgonSurface
import com.argon.ui.theme.ArgonText

/**
 * Browser Extension setup screen (Desktop).
 * Organized as a clean 2x2 grid on expanded screens.
 */
@Composable
fun BrowserScreen(
    bridgeRunning: Boolean,
    bridgeAddress: String,
    bridgeToken: String,
    strings: ArgonStrings,
    isArabic: Boolean,
    isExpanded: Boolean,
    onRestartBridge: () -> Unit,
    onCopyToken: () -> Unit,
    onRegenerateToken: () -> Unit,
    onOpenExtensionFolder: () -> Unit,
    onRepairIntegration: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val card1: @Composable (Modifier) -> Unit = { cardMod ->
        BrowserCard(
            title = if (isArabic) "الجسر المحلي" else "Local Bridge",
            modifier = cardMod,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (bridgeRunning) ArgonPrimary else ArgonDanger),
                )
                Text(
                    text = if (bridgeRunning) {
                        if (isArabic) "يعمل" else "Running"
                    } else {
                        if (isArabic) "متوقف" else "Stopped"
                    },
                    color = if (bridgeRunning) ArgonText else ArgonDanger,
                    style = MaterialTheme.typography.titleSmall,
                )
            }
            ArgonLtrText(text = bridgeAddress, color = ArgonSubtle, style = MaterialTheme.typography.labelMedium)
            Spacer(Modifier.height(4.dp))
            OutlinedButton(
                onClick = onRestartBridge,
                shape = RoundedCornerShape(9.dp),
                border = BorderStroke(1.dp, ArgonBorder),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                modifier = Modifier.height(36.dp).pointerHoverIcon(PointerIcon.Hand),
            ) {
                Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (isArabic) "إعادة تشغيل" else "Restart", style = MaterialTheme.typography.labelMedium)
            }
        }
    }

    val card2: @Composable (Modifier) -> Unit = { cardMod ->
        BrowserCard(
            title = if (isArabic) "رمز المصادقة" else "Bridge Token",
            modifier = cardMod,
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = ArgonInput,
                border = BorderStroke(1.dp, ArgonBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Outlined.Key, contentDescription = null, tint = ArgonSubtle, modifier = Modifier.size(15.dp))
                    ArgonLtrText(
                        text = bridgeToken,
                        color = ArgonText,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onCopyToken,
                    shape = RoundedCornerShape(9.dp),
                    border = BorderStroke(1.dp, ArgonBorder),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier.height(36.dp).pointerHoverIcon(PointerIcon.Hand),
                ) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isArabic) "نسخ" else "Copy", style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = onRegenerateToken,
                    shape = RoundedCornerShape(9.dp),
                    border = BorderStroke(1.dp, ArgonBorder),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier.height(36.dp).pointerHoverIcon(PointerIcon.Hand),
                ) {
                    Text(if (isArabic) "تجديد" else "Regenerate", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }

    val card3: @Composable (Modifier) -> Unit = { cardMod ->
        BrowserCard(
            title = if (isArabic) "خطوات التثبيت" else "Installation Steps",
            modifier = cardMod,
        ) {
            val steps = if (isArabic) {
                listOf(
                    "1. افتح صفحة الإضافات في متصفحك",
                    "2. فعّل وضع المطوّر (Developer mode)",
                    "3. اختر تحميل إضافة غير مضغوطة وحدد مجلد الإضافة",
                )
            } else {
                listOf(
                    "1. Open your browser's Extensions page",
                    "2. Enable Developer mode",
                    "3. Load unpacked and select the extension folder",
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                steps.forEach { step ->
                    Text(step, color = ArgonMuted, style = MaterialTheme.typography.bodySmall)
                }
            }
            OutlinedButton(
                onClick = onOpenExtensionFolder,
                shape = RoundedCornerShape(9.dp),
                border = BorderStroke(1.dp, ArgonBorder),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                modifier = Modifier.height(36.dp).pointerHoverIcon(PointerIcon.Hand),
            ) {
                Icon(Icons.Outlined.FolderOpen, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (isArabic) "فتح مجلد الإضافة" else "Open Extension Folder", style = MaterialTheme.typography.labelMedium)
            }
        }
    }

    val card4: @Composable (Modifier) -> Unit = { cardMod ->
        BrowserCard(
            title = if (isArabic) "إصلاح التكامل" else "Repair Integration",
            modifier = cardMod,
        ) {
            Text(
                text = if (isArabic) {
                    "يسجّل مضيف المراسلة الأصلي (Native Messaging Host) لمتصفحات Chromium وFirefox."
                } else {
                    "Registers the Native Messaging Host manifest for Chromium and Firefox browsers."
                },
                color = ArgonMuted,
                style = MaterialTheme.typography.bodySmall,
            )
            Button(
                onClick = onRepairIntegration,
                shape = RoundedCornerShape(9.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ArgonPrimary, contentColor = ArgonOnPrimary),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                modifier = Modifier.height(36.dp).pointerHoverIcon(PointerIcon.Hand),
            ) {
                Icon(Icons.Outlined.Build, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (isArabic) "إصلاح التكامل" else "Repair Integration", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            }
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = strings.browserSubtitle,
            color = ArgonMuted,
            style = MaterialTheme.typography.bodyMedium,
        )
        if (isExpanded) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                card1(Modifier.weight(1f))
                card2(Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                card3(Modifier.weight(1f))
                card4(Modifier.weight(1f))
            }
        } else {
            card1(Modifier.fillMaxWidth())
            card2(Modifier.fillMaxWidth())
            card3(Modifier.fillMaxWidth())
            card4(Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun BrowserCard(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = ArgonPanel,
        border = BorderStroke(1.dp, ArgonBorder),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = ArgonSurface,
                    modifier = Modifier.size(8.dp),
                ) {}
                Text(title, color = ArgonText, style = MaterialTheme.typography.titleSmall)
            }
            content()
        }
    }
}
