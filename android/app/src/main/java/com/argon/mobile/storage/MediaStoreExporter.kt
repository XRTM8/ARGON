package com.argon.mobile.storage

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.Log
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import androidx.documentfile.provider.DocumentFile
import java.io.File

data class ExportedFile(
    val uri: Uri?,
    val displayPath: String,
    val mimeType: String,
)

object MediaStoreExporter {

    fun exportFile(
        context: Context,
        sourceFile: File,
        displayName: String,
        customTreeUri: Uri? = null,
    ): Result<ExportedFile> {
        if (!sourceFile.exists() || !sourceFile.isFile) {
            return Result.failure(IllegalArgumentException("Source file missing: ${sourceFile.name}"))
        }
        val safeName = sanitizeFilename(displayName.ifBlank { sourceFile.name })
        val ext = safeName.substringAfterLast('.', "")
        val mime = MimeTypeMap.getSingleton()
            .getMimeTypeFromExtension(ext.lowercase())
            ?: "application/octet-stream"

        if (customTreeUri != null) {
            val safResult = exportToSafTree(context, sourceFile, safeName, mime, customTreeUri)
            if (safResult.isSuccess) return safResult
            Log.w("MediaStoreExporter", "SAF export failed, falling back to Downloads: ${safResult.exceptionOrNull()?.message}")
        }

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, safeName)
                    put(MediaStore.Downloads.MIME_TYPE, mime)
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/ARGON")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: error("MediaStore insert returned null")

                try {
                    resolver.openOutputStream(uri)?.use { out ->
                        sourceFile.inputStream().use { input ->
                            input.copyTo(out, bufferSize = 64 * 1024)
                        }
                    } ?: error("Cannot open MediaStore output stream")

                    values.clear()
                    values.put(MediaStore.Downloads.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                    ExportedFile(uri = uri, displayPath = "Downloads/ARGON/$safeName", mimeType = mime)
                } catch (t: Throwable) {
                    resolver.delete(uri, null, null)
                    throw t
                }
            }
        } else {
            runCatching {
                @Suppress("DEPRECATION")
                val dir = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                    "ARGON"
                ).apply { mkdirs() }
                val dest = deduplicateFile(dir, safeName)
                sourceFile.inputStream().use { input ->
                    dest.outputStream().use { out ->
                        input.copyTo(out, bufferSize = 64 * 1024)
                    }
                }
                val uri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    dest
                )
                ExportedFile(uri = uri, displayPath = dest.absolutePath, mimeType = mime)
            }
        }
    }

    private fun exportToSafTree(
        context: Context,
        sourceFile: File,
        safeName: String,
        mime: String,
        treeUri: Uri,
    ): Result<ExportedFile> = runCatching {
        val tree = DocumentFile.fromTreeUri(context, treeUri)
            ?: error("Invalid SAF directory")
        val doc = tree.createFile(mime, safeName)
            ?: error("Cannot create file in selected folder")
        try {
            context.contentResolver.openOutputStream(doc.uri)?.use { out ->
                sourceFile.inputStream().use { input ->
                    input.copyTo(out, bufferSize = 64 * 1024)
                }
            } ?: error("Cannot write to selected folder")
            ExportedFile(uri = doc.uri, displayPath = doc.name ?: safeName, mimeType = mime)
        } catch (t: Throwable) {
            runCatching { doc.delete() }
            throw t
        }
    }

    fun openUri(context: Context, uri: Uri, mimeType: String): Result<Unit> = runCatching {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mimeType)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun shareUri(context: Context, uri: Uri, mimeType: String): Result<Unit> = runCatching {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(sendIntent, null).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun copyUriToStaging(context: Context, uri: Uri, stagingDir: File): File? {
        if (uri.scheme.equals("file", ignoreCase = true)) {
            val path = uri.path ?: return null
            val targetCanonical = runCatching { File(path).canonicalPath }.getOrNull() ?: return null
            val appDataCanonical = runCatching { File(context.applicationInfo.dataDir).canonicalPath }.getOrNull()
            if (appDataCanonical != null &&
                (targetCanonical == appDataCanonical || targetCanonical.startsWith(appDataCanonical + File.separator))
            ) {
                Log.w("MediaStoreExporter", "Refusing file URI inside app private data dir")
                return null
            }
        }
        stagingDir.mkdirs()
        val name = sanitizeFilename(resolveDisplayName(context, uri) ?: "shared_${System.currentTimeMillis()}")
        val dest = deduplicateFile(stagingDir, name)
        return runCatching {
            val stream = context.contentResolver.openInputStream(uri) ?: return null
            stream.use { input ->
                dest.outputStream().use { out ->
                    input.copyTo(out, bufferSize = 64 * 1024)
                }
            }
            dest
        }.onFailure {
            runCatching { dest.delete() }
        }.getOrNull()
    }

    internal fun sanitizeFilename(raw: String): String {
        val base = raw.replace('\\', '/').substringAfterLast('/')
        val cleaned = base
            .replace(Regex("""[\\/:*?"<>|\u0000-\u001F]"""), "_")
            .trim()
            .trim('.')
            .take(180)
        return if (cleaned.isBlank() || cleaned == "." || cleaned == "..") "download" else cleaned
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String? {
        if (uri.scheme == "file") return uri.lastPathSegment
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) return cursor.getString(idx)
                }
            }
        return uri.lastPathSegment
    }

    private fun deduplicateFile(dir: File, name: String): File {
        var candidate = File(dir, name)
        if (!candidate.exists()) return candidate
        val base = name.substringBeforeLast('.', name)
        val ext = name.substringAfterLast('.', "")
        var idx = 1
        while (candidate.exists()) {
            val nextName = if (ext.isNotEmpty() && base != name) "$base ($idx).$ext" else "$name ($idx)"
            candidate = File(dir, nextName)
            idx++
        }
        return candidate
    }
}
