package com.argon.mobile.ui.screens

import androidx.compose.material3.*
import androidx.compose.runtime.*
import com.argon.mobile.ui.UiStrings
import com.argon.mobile.ui.theme.*


@Composable
internal fun SendTextDialog(
    peerName: String,
    strings: UiStrings,
    onDismiss: () -> Unit,
    onSend: (String) -> Unit
) {
    var text by remember { mutableStateOf("") }

    AlertDialog(
        containerColor = ArgonSurface,
        onDismissRequest = onDismiss,
        title = { Text("${strings.sendTextTo} $peerName", color = ArgonTextPrimary) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text(strings.message, color = ArgonTextSecondary) },
                minLines = 3,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ArgonPrimary,
                    unfocusedBorderColor = ArgonBorder,
                    focusedTextColor = ArgonTextPrimary,
                    unfocusedTextColor = ArgonTextPrimary
                )
            )
        },
        confirmButton = {
            Button(
                enabled = text.isNotBlank(),
                onClick = { onSend(text) },
                colors = ButtonDefaults.buttonColors(containerColor = ArgonPrimary, contentColor = ArgonOnPrimary)
            ) { Text(strings.send) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel, color = ArgonTextSecondary) }
        }
    )
}
