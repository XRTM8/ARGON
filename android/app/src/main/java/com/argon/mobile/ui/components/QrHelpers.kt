package com.argon.mobile.ui.components

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter

object QrHelpers {
    fun generateQrBitmap(content: String, sizePx: Int = 512): Bitmap? {
        if (content.isBlank()) return null
        return runCatching {
            val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx)
            val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.RGB_565)
            for (x in 0 until sizePx) {
                for (y in 0 until sizePx) {
                    bmp.setPixel(x, y, if (matrix[x, y]) Color.BLACK else Color.WHITE)
                }
            }
            bmp
        }.getOrNull()
    }

    fun parseQrEndpoint(raw: String): String? {
        val trimmed = raw.trim()
        val cleaned = trimmed
            .removePrefix("argon-flow://")
            .removePrefix("http://")
            .removePrefix("https://")
            .substringBefore("/")
            .trim()
        return cleaned.takeIf { it.contains(":") && it.length >= 9 }
    }
}
