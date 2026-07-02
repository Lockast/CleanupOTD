@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package com.jcmouren.cleanuponthisday.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.jcmouren.cleanuponthisday.data.MediaItem
import com.jcmouren.cleanuponthisday.data.MediaRepository
import com.jcmouren.cleanuponthisday.viewmodel.TodayUiState
import com.jcmouren.cleanuponthisday.viewmodel.TodayViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun TodayScreen(
    viewModel: TodayViewModel,
    onOpenMedia: (Long, Boolean) -> Unit
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()
    val selectedIds by viewModel.selectedIds.collectAsState()
    val snackbarMessage by viewModel.snackbarMessage.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    var showDeleteDialog by remember { mutableStateOf(false) }
    var showMoveDialog by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    val gridState = rememberSaveable(saver = LazyGridState.Saver) { LazyGridState() }

    val deleteLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) viewModel.onDeleteConfirmed()
    }

    val writeLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) viewModel.onWritePermissionGranted()
    }

    val mediaPermissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        arrayOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO)
    } else {
        arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (results.values.any { it }) viewModel.loadMedia() else viewModel.setPermissionRequired()
    }

    LaunchedEffect(Unit) {
        val allGranted = mediaPermissions.all {
            ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
        }
        if (allGranted) viewModel.loadMedia() else permissionLauncher.launch(mediaPermissions)
    }

    LaunchedEffect(snackbarMessage) {
        snackbarMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearSnackbar()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            if (selectedIds.isNotEmpty()) {
                SelectionTopBar(
                    count = selectedIds.size,
                    onClear = viewModel::clearSelection,
                    onSelectAll = viewModel::selectAll
                )
            } else {
                TodayTopBar()
            }
        },
        bottomBar = {
            if (selectedIds.isNotEmpty()) {
                SelectionBottomBar(
                    selectedItems = viewModel.getSelectedItems(),
                    onDelete = { showDeleteDialog = true },
                    onMove = { showMoveDialog = true },
                    onRename = { showRenameDialog = true }
                )
            }
        }
    ) { padding ->
        Box(modifier = Modifier.padding(padding).fillMaxSize()) {
            when (val state = uiState) {
                is TodayUiState.Loading -> {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                }
                is TodayUiState.PermissionRequired -> {
                    PermissionRequiredContent(
                        onGrant = { permissionLauncher.launch(mediaPermissions) },
                        onOpenSettings = {
                            context.startActivity(
                                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                    data = Uri.fromParts("package", context.packageName, null)
                                }
                            )
                        }
                    )
                }
                is TodayUiState.Empty -> EmptyContent()
                is TodayUiState.Success -> {
                    val grouped = state.items.groupBy { it.year }
                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Fixed(3),
                        contentPadding = PaddingValues(4.dp)
                    ) {
                        grouped.entries.sortedByDescending { it.key }.forEach { (year, items) ->
                            item(span = { GridItemSpan(3) }) {
                                YearHeader(year = year)
                            }
                            items(items, key = { it.id }) { item ->
                                MediaThumbnail(
                                    item = item,
                                    isSelected = item.id in selectedIds,
                                    inSelectionMode = selectedIds.isNotEmpty(),
                                    onTap = {
                                        if (selectedIds.isNotEmpty()) {
                                            viewModel.toggleSelection(item.id)
                                        } else {
                                            onOpenMedia(item.id, item.isVideo)
                                        }
                                    },
                                    onLongPress = { viewModel.toggleSelection(item.id) }
                                )
                            }
                        }
                    }
                }
                is TodayUiState.Error -> {
                    Text(
                        text = "Error: ${state.message}",
                        modifier = Modifier.align(Alignment.Center).padding(16.dp)
                    )
                }
            }
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Delete ${selectedIds.size} item(s)?") },
            text = { Text("This will permanently delete the selected media.") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteDialog = false
                    viewModel.requestDelete(deleteLauncher)
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { showDeleteDialog = false }) { Text("Cancel") } }
        )
    }

    if (showMoveDialog) {
        MoveFolderDialog(
            onDismiss = { showMoveDialog = false },
            onConfirm = { path ->
                showMoveDialog = false
                viewModel.moveToFolder(viewModel.getSelectedItems(), path, writeLauncher)
            }
        )
    }

    if (showRenameDialog) {
        viewModel.getSelectedItems().firstOrNull()?.let { item ->
            RenameDialog(
                currentName = item.displayName,
                onDismiss = { showRenameDialog = false },
                onConfirm = { newName ->
                    showRenameDialog = false
                    viewModel.renameItem(item, newName, writeLauncher)
                }
            )
        }
    }

}

@Composable
private fun TodayTopBar() {
    val today = SimpleDateFormat("MMMM d", Locale.getDefault()).format(Date())
    TopAppBar(
        title = {
            Column {
                Text("On this day", fontWeight = FontWeight.SemiBold)
                Text(today, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    )
}

@Composable
private fun SelectionTopBar(count: Int, onClear: () -> Unit, onSelectAll: () -> Unit) {
    TopAppBar(
        navigationIcon = {
            IconButton(onClick = onClear) { Icon(Icons.Default.Close, "Clear selection") }
        },
        title = { Text("$count selected") },
        actions = {
            IconButton(onClick = onSelectAll) { Icon(Icons.Default.SelectAll, "Select all") }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        )
    )
}

@Composable
private fun SelectionBottomBar(
    selectedItems: List<MediaItem>,
    onDelete: () -> Unit,
    onMove: () -> Unit,
    onRename: () -> Unit
) {
    BottomAppBar {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, "Delete") }
            IconButton(onClick = onMove) { Icon(Icons.Default.DriveFileMove, "Move to folder") }
            if (selectedItems.size == 1) {
                IconButton(onClick = onRename) { Icon(Icons.Default.Edit, "Rename") }
            }
        }
    }
}

@Composable
private fun MoveFolderDialog(onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    val context = LocalContext.current
    var buckets by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var selected by remember { mutableStateOf<Pair<String, String>?>(null) }

    LaunchedEffect(Unit) {
        buckets = withContext(Dispatchers.IO) { MediaRepository(context).getAllBuckets() }
        loading = false
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Move to folder") },
        text = {
            when {
                loading -> Box(Modifier.fillMaxWidth().height(100.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                buckets.isEmpty() -> Text("No folders found")
                else -> LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                    items(buckets) { bucket ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selected = bucket }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = selected == bucket, onClick = { selected = bucket })
                            Column(modifier = Modifier.padding(start = 4.dp)) {
                                Text(bucket.first, fontWeight = if (selected == bucket) FontWeight.SemiBold else FontWeight.Normal)
                                if (bucket.second.isNotEmpty()) {
                                    Text(
                                        bucket.second,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { selected?.let { onConfirm(it.second) } },
                enabled = selected != null
            ) { Text("Move") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun RenameDialog(currentName: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    val ext = currentName.substringAfterLast('.', "")
    val baseName = if (ext.isNotEmpty()) currentName.dropLast(ext.length + 1) else currentName
    var newBase by remember { mutableStateOf(baseName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rename") },
        text = {
            OutlinedTextField(
                value = newBase,
                onValueChange = { newBase = it },
                label = { Text("File name") },
                suffix = { if (ext.isNotEmpty()) Text(".$ext") },
                singleLine = true
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val finalName = if (ext.isNotEmpty()) "$newBase.$ext" else newBase
                    if (newBase.isNotBlank()) onConfirm(finalName)
                },
                enabled = newBase.isNotBlank()
            ) { Text("Rename") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@ExperimentalFoundationApi
@Composable
private fun MediaThumbnail(
    item: MediaItem,
    isSelected: Boolean,
    inSelectionMode: Boolean,
    onTap: () -> Unit,
    onLongPress: () -> Unit
) {
    Box(
        modifier = Modifier
            .padding(2.dp)
            .aspectRatio(1f)
            .clip(RoundedCornerShape(4.dp))
            .combinedClickable(onClick = onTap, onLongClick = onLongPress)
            .then(
                if (isSelected) Modifier.border(3.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(4.dp))
                else Modifier
            )
    ) {
        AsyncImage(
            model = ImageRequest.Builder(LocalContext.current)
                .data(item.uri)
                .crossfade(true)
                .build(),
            contentDescription = item.displayName,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        if (item.isVideo) {
            Icon(
                Icons.Default.PlayCircle,
                contentDescription = null,
                modifier = Modifier.align(Alignment.Center).size(32.dp),
                tint = Color.White.copy(alpha = 0.9f)
            )
        }
        if (isSelected) {
            Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)))
            Icon(
                Icons.Default.CheckCircle,
                contentDescription = null,
                modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(20.dp),
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun YearHeader(year: Int) {
    Text(
        text = year.toString(),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp)
    )
}

@Composable
private fun PermissionRequiredContent(onGrant: () -> Unit, onOpenSettings: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(Icons.Default.Photo, null, modifier = Modifier.size(64.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(16.dp))
        Text("Media access required", style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(
            "This app needs access to your photos and videos to show memories from this day in previous years.",
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = onGrant) { Text("Grant access") }
        Spacer(Modifier.height(8.dp))
        TextButton(onClick = onOpenSettings) { Text("Open app settings") }
    }
}

@Composable
private fun EmptyContent() {
    val today = SimpleDateFormat("MMMM d", Locale.getDefault()).format(Date())
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(Icons.Default.PhotoLibrary, null, modifier = Modifier.size(64.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(16.dp))
        Text("Nothing from this day", style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(
            "No photos or videos found taken on $today in any previous year.",
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
