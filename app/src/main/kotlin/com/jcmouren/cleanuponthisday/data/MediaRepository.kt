package com.jcmouren.cleanuponthisday.data

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar

class MediaRepository(private val context: Context) {

    suspend fun getMediaForToday(): List<MediaItem> = withContext(Dispatchers.IO) {
        val cal = Calendar.getInstance()
        val month = cal.get(Calendar.MONTH) + 1
        val day = cal.get(Calendar.DAY_OF_MONTH)

        val images = queryMedia(
            uri = MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            isVideo = false,
            targetMonth = month,
            targetDay = day
        )
        val videos = queryMedia(
            uri = MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
            isVideo = true,
            targetMonth = month,
            targetDay = day
        )

        (images + videos)
            .sortedWith(compareByDescending<MediaItem> { it.year }.thenByDescending { it.dateTaken })
    }

    private fun queryMedia(
        uri: Uri,
        isVideo: Boolean,
        targetMonth: Int,
        targetDay: Int
    ): List<MediaItem> {
        val projection = buildList {
            add(MediaStore.MediaColumns._ID)
            add(MediaStore.MediaColumns.DISPLAY_NAME)
            add(MediaStore.MediaColumns.MIME_TYPE)
            add(MediaStore.MediaColumns.DATE_TAKEN)
            add(MediaStore.MediaColumns.DATE_MODIFIED)
            add(MediaStore.MediaColumns.BUCKET_DISPLAY_NAME)
            add(MediaStore.MediaColumns.WIDTH)
            add(MediaStore.MediaColumns.HEIGHT)
            add(MediaStore.MediaColumns.SIZE)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.MediaColumns.RELATIVE_PATH)
            }
            if (isVideo) add(MediaStore.Video.VideoColumns.DURATION)
        }.toTypedArray()

        val results = mutableListOf<MediaItem>()
        context.contentResolver.query(
            uri,
            projection,
            null,
            null,
            "${MediaStore.MediaColumns.DATE_TAKEN} DESC"
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
            val nameCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
            val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE)
            val dateTakenCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_TAKEN)
            val dateModCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_MODIFIED)
            val bucketCol = cursor.getColumnIndex(MediaStore.MediaColumns.BUCKET_DISPLAY_NAME)
            val widthCol = cursor.getColumnIndex(MediaStore.MediaColumns.WIDTH)
            val heightCol = cursor.getColumnIndex(MediaStore.MediaColumns.HEIGHT)
            val sizeCol = cursor.getColumnIndex(MediaStore.MediaColumns.SIZE)
            val relPathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
                cursor.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH) else -1
            val durationCol = if (isVideo) cursor.getColumnIndex(MediaStore.Video.VideoColumns.DURATION) else -1

            while (cursor.moveToNext()) {
                val dateTakenMs = cursor.getLong(dateTakenCol).takeIf { it > 0 }
                    ?: (cursor.getLong(dateModCol) * 1000L)

                val cal = Calendar.getInstance().apply { timeInMillis = dateTakenMs }
                val itemMonth = cal.get(Calendar.MONTH) + 1
                val itemDay = cal.get(Calendar.DAY_OF_MONTH)

                if (itemMonth != targetMonth || itemDay != targetDay) continue

                val id = cursor.getLong(idCol)
                val contentUri = Uri.withAppendedPath(uri, id.toString())

                results.add(
                    MediaItem(
                        id = id,
                        uri = contentUri,
                        displayName = cursor.getString(nameCol) ?: "",
                        mimeType = cursor.getString(mimeCol) ?: "",
                        dateTaken = dateTakenMs,
                        bucketName = if (bucketCol >= 0) cursor.getString(bucketCol) ?: "" else "",
                        width = if (widthCol >= 0) cursor.getInt(widthCol) else 0,
                        height = if (heightCol >= 0) cursor.getInt(heightCol) else 0,
                        duration = if (durationCol >= 0) cursor.getLong(durationCol) else 0L,
                        isVideo = isVideo,
                        relativePath = if (relPathCol >= 0) cursor.getString(relPathCol) ?: "" else "",
                        size = if (sizeCol >= 0) cursor.getLong(sizeCol) else 0L
                    )
                )
            }
        }
        return results
    }

    suspend fun getAllBuckets(): List<Pair<String, String>> = withContext(Dispatchers.IO) {
        val buckets = mutableSetOf<Pair<String, String>>()
        listOf(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        ).forEach { uri ->
            context.contentResolver.query(
                uri,
                arrayOf(MediaStore.MediaColumns.BUCKET_DISPLAY_NAME, MediaStore.MediaColumns.RELATIVE_PATH),
                null, null, null
            )?.use { cursor ->
                val nameCol = cursor.getColumnIndex(MediaStore.MediaColumns.BUCKET_DISPLAY_NAME)
                val pathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
                    cursor.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH) else -1
                while (cursor.moveToNext()) {
                    val name = if (nameCol >= 0) cursor.getString(nameCol) ?: continue else continue
                    val path = if (pathCol >= 0) cursor.getString(pathCol) ?: "" else ""
                    buckets.add(Pair(name, path))
                }
            }
        }
        buckets.toList().sortedBy { it.first }
    }

    suspend fun renameItem(item: MediaItem, newName: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, newName)
            }
            val updated = context.contentResolver.update(item.uri, values, null, null)
            updated > 0
        } catch (e: Exception) {
            false
        }
    }

    suspend fun moveItemToPath(item: MediaItem, relativePath: String): Boolean = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return@withContext false
        try {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            context.contentResolver.update(item.uri, values, null, null)
            val clearPending = ContentValues().apply {
                put(MediaStore.MediaColumns.IS_PENDING, 0)
            }
            context.contentResolver.update(item.uri, clearPending, null, null)
            true
        } catch (e: Exception) {
            false
        }
    }

    suspend fun deleteFromMediaStore(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        try {
            val deleted = context.contentResolver.delete(uri, null, null)
            deleted > 0
        } catch (e: Exception) {
            false
        }
    }
}
