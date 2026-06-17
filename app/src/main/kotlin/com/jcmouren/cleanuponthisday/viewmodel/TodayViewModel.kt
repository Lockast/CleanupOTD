package com.jcmouren.cleanuponthisday.viewmodel

import android.content.Context
import android.os.Build
import android.provider.MediaStore
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jcmouren.cleanuponthisday.data.MediaItem
import com.jcmouren.cleanuponthisday.data.MediaRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed class TodayUiState {
    object Loading : TodayUiState()
    object PermissionRequired : TodayUiState()
    object Empty : TodayUiState()
    data class Success(val items: List<MediaItem>) : TodayUiState()
    data class Error(val message: String) : TodayUiState()
}

class TodayViewModel(private val context: Context) : ViewModel() {

    private val repository = MediaRepository(context)

    private val _uiState = MutableStateFlow<TodayUiState>(TodayUiState.Loading)
    val uiState: StateFlow<TodayUiState> = _uiState.asStateFlow()

    private val _selectedIds = MutableStateFlow<Set<Long>>(emptySet())
    val selectedIds: StateFlow<Set<Long>> = _selectedIds.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private var pendingRenameTarget: Pair<MediaItem, String>? = null
    private var pendingMoveTarget: Pair<List<MediaItem>, String>? = null

    fun loadMedia() {
        viewModelScope.launch {
            _uiState.value = TodayUiState.Loading
            try {
                val items = repository.getMediaForToday()
                _uiState.value = if (items.isEmpty()) TodayUiState.Empty else TodayUiState.Success(items)
            } catch (e: Exception) {
                _uiState.value = TodayUiState.Error(e.message ?: "Unknown error")
            }
        }
    }

    fun setPermissionRequired() {
        _uiState.value = TodayUiState.PermissionRequired
    }

    fun toggleSelection(id: Long) {
        _selectedIds.value = _selectedIds.value.toMutableSet().apply {
            if (contains(id)) remove(id) else add(id)
        }
    }

    fun clearSelection() {
        _selectedIds.value = emptySet()
    }

    fun selectAll() {
        val state = _uiState.value
        if (state is TodayUiState.Success) {
            _selectedIds.value = state.items.map { it.id }.toSet()
        }
    }

    fun getSelectedItems(): List<MediaItem> {
        val state = _uiState.value as? TodayUiState.Success ?: return emptyList()
        return state.items.filter { it.id in _selectedIds.value }
    }

    fun requestDelete(launcher: ActivityResultLauncher<IntentSenderRequest>) {
        val items = getSelectedItems()
        if (items.isEmpty()) return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val pendingIntent = MediaStore.createDeleteRequest(context.contentResolver, items.map { it.uri })
            launcher.launch(IntentSenderRequest.Builder(pendingIntent.intentSender).build())
        } else {
            viewModelScope.launch {
                var deleted = 0
                items.forEach { if (repository.deleteFromMediaStore(it.uri)) deleted++ }
                showSnackbar("Deleted $deleted item(s)")
                clearSelection()
                loadMedia()
            }
        }
    }

    fun onDeleteConfirmed() {
        viewModelScope.launch {
            clearSelection()
            loadMedia()
        }
    }

    fun renameItem(item: MediaItem, newName: String, launcher: ActivityResultLauncher<IntentSenderRequest>?) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            pendingRenameTarget = Pair(item, newName)
            val pendingIntent = MediaStore.createWriteRequest(context.contentResolver, listOf(item.uri))
            launcher?.launch(IntentSenderRequest.Builder(pendingIntent.intentSender).build())
        } else {
            viewModelScope.launch {
                val success = repository.renameItem(item, newName)
                showSnackbar(if (success) "Renamed to $newName" else "Rename failed")
                if (success) loadMedia()
            }
        }
    }

    fun moveToFolder(items: List<MediaItem>, relativePath: String, launcher: ActivityResultLauncher<IntentSenderRequest>?) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            pendingMoveTarget = Pair(items, relativePath)
            val pendingIntent = MediaStore.createWriteRequest(context.contentResolver, items.map { it.uri })
            launcher?.launch(IntentSenderRequest.Builder(pendingIntent.intentSender).build())
        } else {
            viewModelScope.launch {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    var moved = 0
                    items.forEach { if (repository.moveItemToPath(it, relativePath)) moved++ }
                    showSnackbar("Moved $moved item(s)")
                    clearSelection()
                    loadMedia()
                } else {
                    showSnackbar("Move requires Android 10+")
                }
            }
        }
    }

    fun onWritePermissionGranted() {
        pendingRenameTarget?.let { (item, newName) ->
            viewModelScope.launch {
                val success = repository.renameItem(item, newName)
                showSnackbar(if (success) "Renamed to $newName" else "Rename failed")
                if (success) loadMedia()
                pendingRenameTarget = null
            }
        }
        pendingMoveTarget?.let { (items, path) ->
            viewModelScope.launch {
                var moved = 0
                items.forEach { if (repository.moveItemToPath(it, path)) moved++ }
                showSnackbar("Moved $moved item(s)")
                clearSelection()
                loadMedia()
                pendingMoveTarget = null
            }
        }
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    private fun showSnackbar(message: String) {
        _snackbarMessage.value = message
    }
}
