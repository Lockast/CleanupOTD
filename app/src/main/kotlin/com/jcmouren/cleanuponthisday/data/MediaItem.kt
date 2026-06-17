package com.jcmouren.cleanuponthisday.data

import android.net.Uri
import java.util.Calendar

data class MediaItem(
    val id: Long,
    val uri: Uri,
    val displayName: String,
    val mimeType: String,
    val dateTaken: Long,
    val bucketName: String,
    val width: Int,
    val height: Int,
    val duration: Long,
    val isVideo: Boolean,
    val relativePath: String,
    val size: Long
) {
    val year: Int
        get() = Calendar.getInstance().apply { timeInMillis = dateTaken }.get(Calendar.YEAR)
}
