package com.shasant.androp.server

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream

interface FileSink {
    fun openOutput(fileName: String, mimeType: String): OpenedFileSink
}

interface OpenedFileSink : AutoCloseable {
    val outputStream: OutputStream
    val displayLocation: String
    fun commit()
    fun abort()
}

class DirectoryFileSink(private val rootDir: File) : FileSink {
    override fun openOutput(fileName: String, mimeType: String): OpenedFileSink {
        if (!rootDir.exists()) rootDir.mkdirs()
        val safeName = sanitizeFileName(fileName)
        var target = File(rootDir, safeName)
        var index = 1
        while (target.exists()) {
            val dot = safeName.lastIndexOf('.')
            val numbered = if (dot > 0) {
                "${safeName.substring(0, dot)} ($index)${safeName.substring(dot)}"
            } else {
                "$safeName ($index)"
            }
            target = File(rootDir, numbered)
            index++
        }
        val stream = FileOutputStream(target)
        return object : OpenedFileSink {
            override val outputStream: OutputStream = stream
            override val displayLocation: String = target.absolutePath
            override fun commit() {
                stream.flush()
                stream.close()
            }
            override fun abort() {
                runCatching { stream.close() }
                runCatching { target.delete() }
            }
            override fun close() {
                runCatching { stream.close() }
            }
        }
    }
}

class MediaStoreFileSink(private val context: Context) : FileSink {
    override fun openOutput(fileName: String, mimeType: String): OpenedFileSink {
        val safeName = sanitizeFileName(fileName)
        val effectiveMime = mimeType.ifBlank { guessMimeType(safeName) }

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            val baseDir = when {
                effectiveMime.startsWith("image/") -> Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
                effectiveMime.startsWith("video/") -> Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)
                else -> Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            }
            return DirectoryFileSink(File(baseDir, "Androp")).openOutput(safeName, effectiveMime)
        }

        val resolver = context.contentResolver
        val (collection, relativePath, label) = when {
            effectiveMime.startsWith("image/") -> Triple(
                MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY),
                "${Environment.DIRECTORY_PICTURES}/Androp",
                "Pictures/Androp"
            )
            effectiveMime.startsWith("video/") -> Triple(
                MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY),
                "${Environment.DIRECTORY_MOVIES}/Androp",
                "Movies/Androp"
            )
            else -> Triple(
                MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY),
                "${Environment.DIRECTORY_DOWNLOADS}/Androp",
                "Downloads/Androp"
            )
        }

        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, safeName)
            put(MediaStore.MediaColumns.MIME_TYPE, effectiveMime)
            put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }

        val uri = resolver.insert(collection, values)
            ?: throw IllegalStateException("Failed to create MediaStore entry for $safeName")

        val stream = resolver.openOutputStream(uri)
            ?: throw IllegalStateException("Failed to open output stream for $safeName")

        return object : OpenedFileSink {
            override val outputStream: OutputStream = stream
            override val displayLocation: String = "$label/$safeName"

            override fun commit() {
                stream.flush()
                stream.close()
                val done = ContentValues().apply {
                    put(MediaStore.MediaColumns.IS_PENDING, 0)
                }
                resolver.update(uri, done, null, null)
            }

            override fun abort() {
                runCatching { stream.close() }
                runCatching { resolver.delete(uri, null, null) }
            }

            override fun close() {
                runCatching { stream.close() }
            }
        }
    }
}

fun sanitizeFileName(raw: String): String {
    val base = raw.substringAfterLast('/').substringAfterLast('\\').trim()
    val cleaned = base.replace(Regex("[^a-zA-Z0-9._()\\- ]"), "_")
    return cleaned.ifBlank { "androp_${System.currentTimeMillis()}.bin" }
}

fun guessMimeType(name: String): String {
    return when (name.substringAfterLast('.', "").lowercase()) {
        "jpg", "jpeg" -> "image/jpeg"
        "png" -> "image/png"
        "heic", "heif" -> "image/heic"
        "webp" -> "image/webp"
        "gif" -> "image/gif"
        "mp4", "m4v" -> "video/mp4"
        "mov" -> "video/quicktime"
        "pdf" -> "application/pdf"
        "zip" -> "application/zip"
        "txt" -> "text/plain"
        else -> "application/octet-stream"
    }
}
