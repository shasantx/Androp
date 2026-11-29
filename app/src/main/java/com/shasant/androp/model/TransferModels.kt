package com.shasant.androp.model

import android.net.Uri

enum class TransferMode {
    RECEIVE,
    SEND
}

enum class OfferStatus {
    PENDING,
    ACCEPTED,
    DECLINED
}

data class OfferedFile(
    val name: String,
    val size: Long,
    val mime: String
)

data class IncomingOffer(
    val id: String,
    val senderName: String,
    val files: List<OfferedFile>,
    val previewBase64: String? = null,
    val status: OfferStatus = OfferStatus.PENDING,
    val createdAt: Long = System.currentTimeMillis()
) {
    val totalBytes: Long get() = files.sumOf { it.size.coerceAtLeast(0L) }

    fun summaryText(): String {
        val count = files.size
        val allPhotos = files.isNotEmpty() && files.all { it.mime.startsWith("image/") }
        val allVideos = files.isNotEmpty() && files.all { it.mime.startsWith("video/") }
        val noun = when {
            allPhotos -> if (count == 1) "photo" else "photos"
            allVideos -> if (count == 1) "video" else "videos"
            else -> if (count == 1) "item" else "items"
        }
        return "$senderName would like to share $count $noun"
    }
}

data class OutgoingFile(
    val id: String,
    val uri: Uri?,
    val name: String,
    val size: Long,
    val mime: String,
    val localPath: String? = null
)

data class ActiveTransfer(
    val offerId: String,
    val fileName: String,
    val fileIndex: Int,
    val totalFiles: Int,
    val bytesTransferred: Long,
    val totalBytes: Long,
    val speedBytesPerSec: Long,
    val direction: TransferMode
) {
    val progress: Float
        get() = if (totalBytes > 0L) (bytesTransferred.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
}

data class TransferRecord(
    val id: String,
    val fileName: String,
    val size: Long,
    val mime: String,
    val direction: TransferMode,
    val peerName: String,
    val timestamp: Long = System.currentTimeMillis(),
    val savedLocation: String = ""
)
