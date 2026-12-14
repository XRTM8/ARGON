package com.argon.mobile.storage

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import java.io.File

object MediaStoreExporter {

    fun exportToDownloads(context: Context, sourceFile: File, displayName: String): Result<String> {
        if (!sourceFile.exists() || !sourceFile.isFile) {
            return Result.failure(IllegalArgumentException("Source file missing: ${sourceFile.name}"))
        }
        val safeName = displayName.ifBlank { sourceFile.name }
        val ext = safeName.substringAfterLast('.', "")
        val mime = MimeTypeMap.getSingleton()
            .getMimeTypeFromExtension(ext.lowercase())
            ?: "application/octet-stream"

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
                    "Downloads/ARGON/$safeName"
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
                dest.absolutePath
            }
        }
    }

    fun copyUriToStaging(context: Context, uri: Uri, stagingDir: File): File? {
        stagingDir.mkdirs()
        val name = resolveDisplayName(context, uri)
            ?.replace(Regex("""[\\/:*?"<>|]"""), "_")
            ?: "shared_${System.currentTimeMillis()}"
        val dest = deduplicateFile(stagingDir, name)
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                dest.outputStream().use { out ->
                    input.copyTo(out, bufferSize = 64 * 1024)
                }
            } ?: return null
            dest
        }.getOrNull()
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
