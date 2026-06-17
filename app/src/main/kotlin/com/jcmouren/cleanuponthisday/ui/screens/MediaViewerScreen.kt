@file:OptIn(ExperimentalMaterial3Api::class)

package com.jcmouren.cleanuponthisday.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.jcmouren.cleanuponthisday.data.MediaItem
import com.jcmouren.cleanuponthisday.data.MediaRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun MediaViewerScreen(
    mediaId: Long,
    isVideo: Boolean,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val repository = remember { MediaRepository(context) }
    var item by remember { mutableStateOf<MediaItem?>(null) }

    LaunchedEffect(mediaId) {
        item = withContext(Dispatchers.IO) {
            repository.getMediaForToday().find { it.id == mediaId }
        }
    }

    val currentItem = item

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, "Back")
                    }
                },
                title = { Text(currentItem?.displayName ?: "") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Black.copy(alpha = 0.5f),
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White
                )
            )
        }
    ) { padding ->
        if (currentItem == null) {
            Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .background(Color.Black),
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(currentItem.uri)
                        .crossfade(true)
                        .build(),
                    contentDescription = currentItem.displayName,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )

                if (currentItem.isVideo) {
                    FilledIconButton(
                        onClick = {
                            val intent = Intent(Intent.ACTION_VIEW).apply {
                                setDataAndType(currentItem.uri, currentItem.mimeType)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(intent, "Play video"))
                        },
                        modifier = Modifier.size(72.dp)
                    ) {
                        Icon(
                            Icons.Default.PlayArrow,
                            contentDescription = "Play video",
                            modifier = Modifier.size(40.dp)
                        )
                    }
                }
            }

            Column(modifier = Modifier.padding(16.dp)) {
                MetadataSection(item = currentItem)
            }
        }
    }
}

@Composable
private fun MetadataSection(item: MediaItem) {
    val dateFormat = SimpleDateFormat("EEEE, MMMM d, yyyy 'at' HH:mm", Locale.getDefault())
    val dateString = dateFormat.format(Date(item.dateTaken))

    Text(
        text = "Details",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(bottom = 12.dp)
    )

    MetadataRow("Date taken", dateString)
    MetadataRow("Year", item.year.toString())
    MetadataRow("Folder", item.bucketName.ifEmpty { "Unknown" })
    MetadataRow("File name", item.displayName)
    MetadataRow("Type", item.mimeType.ifEmpty { if (item.isVideo) "video" else "image" })
    if (item.width > 0 && item.height > 0) {
        MetadataRow("Dimensions", "${item.width} × ${item.height}")
    }
    if (item.size > 0) {
        MetadataRow("Size", formatSize(item.size))
    }
    if (item.isVideo && item.duration > 0) {
        MetadataRow("Duration", formatDuration(item.duration))
    }
    if (item.relativePath.isNotEmpty()) {
        MetadataRow("Path", item.relativePath)
    }
}

@Composable
private fun MetadataRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.4f)
        )
        Text(
            text = value,
            modifier = Modifier.weight(0.6f)
        )
    }
    HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
}

private fun formatSize(bytes: Long): String {
    return when {
        bytes < 1024 -> "$bytes B"
        bytes < 1024 * 1024 -> "${bytes / 1024} KB"
        bytes < 1024 * 1024 * 1024 -> "${bytes / (1024 * 1024)} MB"
        else -> "${bytes / (1024 * 1024 * 1024)} GB"
    }
}

private fun formatDuration(ms: Long): String {
    val seconds = ms / 1000
    val minutes = seconds / 60
    val hours = minutes / 60
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes % 60, seconds % 60)
    } else {
        "%d:%02d".format(minutes, seconds % 60)
    }
}
