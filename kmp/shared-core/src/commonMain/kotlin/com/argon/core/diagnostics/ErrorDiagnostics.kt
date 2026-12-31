package com.argon.core.diagnostics

enum class ErrorRecovery {
    REFRESH_URL,
    RETRY,
    STORAGE,
    FLOW_NETWORK,
    NONE,
}

enum class PeerDeviceKind {
    PHONE,
    DESKTOP,
    GENERIC,
}

data class ErrorDiagnosis(
    val code: String,
    val recovery: ErrorRecovery,
    val title: String,
    val detail: String,
    val actionLabel: String,
)

object ErrorDiagnostics {
    fun diagnose(rawMessage: String?, isArabic: Boolean): ErrorDiagnosis? {
        val raw = rawMessage?.trim().orEmpty()
        if (raw.isEmpty()) return null
        val lower = raw.lowercase()

        return when {
            lower.contains("403") || lower.contains("401") || lower.contains("expired") ||
                lower.contains("unauthorized") || lower.contains("forbidden") -> ErrorDiagnosis(
                code = "auth_expired",
                recovery = ErrorRecovery.REFRESH_URL,
                title = if (isArabic) "انتهت صلاحية الرابط أو تم رفض الوصول" else "Link expired or access denied",
                detail = if (isArabic) "حدّث رابط التنزيل للمتابعة من حيث توقف." else "Refresh the download URL to resume where it stopped.",
                actionLabel = if (isArabic) "تحديث الرابط" else "Refresh URL",
            )

            lower.contains("404") || lower.contains("not found") -> ErrorDiagnosis(
                code = "not_found",
                recovery = ErrorRecovery.REFRESH_URL,
                title = if (isArabic) "الملف غير موجود على الخادم (404)" else "File not found on server (404)",
                detail = if (isArabic) "تحقق من الرابط أو أدخل رابطاً محدثاً." else "Verify the link or provide an updated URL.",
                actionLabel = if (isArabic) "تحديث الرابط" else "Refresh URL",
            )

            lower.contains("429") || lower.contains("too many requests") || lower.contains("rate limit") -> ErrorDiagnosis(
                code = "rate_limited",
                recovery = ErrorRecovery.RETRY,
                title = if (isArabic) "تم تقييد الطلبات مؤقتاً (429)" else "Rate limited by server (429)",
                detail = if (isArabic) "انتظر لحظة ثم أعد المحاولة." else "Wait a moment, then retry the download.",
                actionLabel = if (isArabic) "إعادة المحاولة" else "Retry",
            )

            lower.contains("no space") || lower.contains("disk full") || lower.contains("enospc") ||
                lower.contains("insufficient storage") -> ErrorDiagnosis(
                code = "storage_full",
                recovery = ErrorRecovery.STORAGE,
                title = if (isArabic) "مساحة التخزين غير كافية" else "Not enough storage space",
                detail = if (isArabic) "فرّغ مساحة أو اختر مجلد حفظ آخر في الإعدادات." else "Free up space or choose another folder in Settings.",
                actionLabel = if (isArabic) "تغيير المجلد" else "Check Storage",
            )

            lower.contains("permission") || lower.contains("eacces") || lower.contains("access is denied") -> ErrorDiagnosis(
                code = "permission_denied",
                recovery = ErrorRecovery.STORAGE,
                title = if (isArabic) "تعذّر الكتابة إلى مجلد الحفظ" else "Write permission denied",
                detail = if (isArabic) "أعد اختيار مجلد الحفظ من الإعدادات لمنح الصلاحية." else "Re-select your save folder in Settings to restore access.",
                actionLabel = if (isArabic) "تغيير المجلد" else "Check Storage",
            )

            lower.contains("checksum") || lower.contains("hash mismatch") || lower.contains("sha256") -> ErrorDiagnosis(
                code = "checksum_mismatch",
                recovery = ErrorRecovery.RETRY,
                title = if (isArabic) "عدم تطابق بصمة الملف" else "Checksum verification failed",
                detail = if (isArabic) "قد يكون الملف تالفاً أثناء النقل. أعد المحاولة." else "The file may have been corrupted in transit. Retry the download.",
                actionLabel = if (isArabic) "إعادة المحاولة" else "Retry",
            )

            lower.contains("tls") || lower.contains("ssl") || lower.contains("certificate") ||
                lower.contains("cert") || lower.contains("handshake") -> ErrorDiagnosis(
                code = "tls_error",
                recovery = ErrorRecovery.RETRY,
                title = if (isArabic) "فشل التحقق من أمان الاتصال (TLS)" else "Secure connection (TLS) failed",
                detail = if (isArabic) "تأكد من تاريخ الجهاز والشبكة ثم أعد المحاولة." else "Check device date/network and try again.",
                actionLabel = if (isArabic) "إعادة المحاولة" else "Retry",
            )

            lower.contains("flow") || lower.contains("peer offline") || lower.contains("pairing") ||
                lower.contains("rejected") || lower.contains("declined") -> diagnoseFlowError(raw, isArabic)!!

            lower.contains("timeout") || lower.contains("timed out") || lower.contains("network") ||
                lower.contains("connection") || lower.contains("dns") || lower.contains("unknownhost") ||
                lower.contains("econnreset") -> ErrorDiagnosis(
                code = "network",
                recovery = ErrorRecovery.RETRY,
                title = if (isArabic) "انقطع الاتصال بالشبكة" else "Network connection failed",
                detail = if (isArabic) "تحقق من الإنترنت وأعد المحاولة." else "Check your connection and retry.",
                actionLabel = if (isArabic) "إعادة المحاولة" else "Retry",
            )

            else -> ErrorDiagnosis(
                code = "generic",
                recovery = ErrorRecovery.RETRY,
                title = if (isArabic) "تعذّر إكمال التنزيل" else "Download failed",
                detail = raw,
                actionLabel = if (isArabic) "إعادة المحاولة" else "Retry",
            )
        }
    }

    fun diagnoseFlowError(rawMessage: String?, isArabic: Boolean): ErrorDiagnosis? {
        val raw = rawMessage?.trim().orEmpty()
        if (raw.isEmpty()) return null
        val lower = raw.lowercase()

        return when {
            lower.contains("rejected") || lower.contains("declined") -> ErrorDiagnosis(
                code = "flow_rejected",
                recovery = ErrorRecovery.NONE,
                title = if (isArabic) "تم رفض النقل من الجهاز الآخر" else "Transfer declined by peer",
                detail = if (isArabic) "أعد إرسال الطلب بعد موافقة الطرف الآخر." else "Resend after the receiving device approves the transfer.",
                actionLabel = if (isArabic) "إغلاق" else "Dismiss",
            )

            lower.contains("cancelled") || lower.contains("canceled") -> ErrorDiagnosis(
                code = "flow_cancelled",
                recovery = ErrorRecovery.NONE,
                title = if (isArabic) "تم إلغاء النقل" else "Transfer cancelled",
                detail = if (isArabic) "أُلغي النقل قبل اكتماله." else "The transfer was cancelled before finishing.",
                actionLabel = if (isArabic) "إغلاق" else "Dismiss",
            )

            lower.contains("pairing") || lower.contains("untrusted") || lower.contains("not paired") -> ErrorDiagnosis(
                code = "flow_pairing",
                recovery = ErrorRecovery.FLOW_NETWORK,
                title = if (isArabic) "فشل الاقتران الآمن" else "Secure pairing failed",
                detail = if (isArabic) "تحقق من رمز الاقتران وأعد المحاولة مع الجهاز." else "Verify the pairing code and pair with the device again.",
                actionLabel = if (isArabic) "إعادة الاقتران" else "Pair Again",
            )

            lower.contains("peer offline") || lower.contains("unreachable") ||
                lower.contains("connection refused") || lower.contains("no route") -> ErrorDiagnosis(
                code = "flow_offline",
                recovery = ErrorRecovery.FLOW_NETWORK,
                title = if (isArabic) "الجهاز الآخر غير متاح على الشبكة" else "Peer is unreachable on LAN",
                detail = if (isArabic) "تأكد أن الجهازين على نفس شبكة Wi-Fi وأن Flow مفعّل." else "Ensure both devices share the same Wi-Fi network and Flow is enabled.",
                actionLabel = if (isArabic) "إعادة الاتصال" else "Reconnect",
            )

            else -> ErrorDiagnosis(
                code = "flow_generic",
                recovery = ErrorRecovery.FLOW_NETWORK,
                title = if (isArabic) "تعذّر إكمال نقل Flow" else "Flow transfer failed",
                detail = raw,
                actionLabel = if (isArabic) "إعادة المحاولة" else "Retry",
            )
        }
    }

    fun inferPeerDeviceKind(peerName: String): PeerDeviceKind {
        val lower = peerName.lowercase()
        val phoneHints = listOf(
            "phone", "pixel", "galaxy", "sm-", "redmi", "poco",
            "oneplus", "android", "iphone", "ipad", "oppo", "xiaomi", "vivo", "realme",
        )
        val desktopHints = listOf(
            "pc", "desktop", "laptop", "notebook", "macbook", "imac", "win", "linux", "workstation",
        )
        return when {
            phoneHints.any { lower.contains(it) } -> PeerDeviceKind.PHONE
            desktopHints.any { lower.contains(it) } -> PeerDeviceKind.DESKTOP
            else -> PeerDeviceKind.GENERIC
        }
    }
}
