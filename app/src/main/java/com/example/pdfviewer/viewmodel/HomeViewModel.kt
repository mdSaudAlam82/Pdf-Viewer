package com.example.pdfviewer.viewmodel

import android.app.Application
import android.content.ContentUris
import android.database.Cursor
import android.net.Uri
import android.provider.MediaStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class PdfFile(
    val name: String,
    val path: String,
    val uri: Uri,
    val size: Long,
    val dateModified: Long
)

sealed class HomeUiState {
    object Loading : HomeUiState()
    data class Success(val pdfs: List<PdfFile>) : HomeUiState()
    object Empty : HomeUiState()
    object PermissionNeeded : HomeUiState()
}

class HomeViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow<HomeUiState>(HomeUiState.Loading)
    val uiState: StateFlow<HomeUiState> = _uiState

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery

    private var allPdfs: List<PdfFile> = emptyList()

    fun loadPdfs() {
        viewModelScope.launch(Dispatchers.IO) {
            val pdfs = scanPdfs()
            allPdfs = pdfs
            _uiState.value = if (pdfs.isEmpty()) HomeUiState.Empty
            else HomeUiState.Success(pdfs)
        }
    }

    fun search(query: String) {
        _searchQuery.value = query
        val filtered = if (query.isEmpty()) allPdfs
        else allPdfs.filter { it.name.contains(query, ignoreCase = true) }
        _uiState.value = if (filtered.isEmpty()) HomeUiState.Empty
        else HomeUiState.Success(filtered)
    }

    fun sortByName() {
        val sorted = allPdfs.sortedBy { it.name.lowercase() }
        _uiState.value = HomeUiState.Success(sorted)
    }

    fun sortBySize() {
        val sorted = allPdfs.sortedByDescending { it.size }
        _uiState.value = HomeUiState.Success(sorted)
    }

    fun sortByDate() {
        val sorted = allPdfs.sortedByDescending { it.dateModified }
        _uiState.value = HomeUiState.Success(sorted)
    }

    private fun scanPdfs(): List<PdfFile> {
        val pdfs = mutableListOf<PdfFile>()
        val collection = MediaStore.Files.getContentUri("external")

        val projection = arrayOf(
            MediaStore.Files.FileColumns._ID,
            MediaStore.Files.FileColumns.DISPLAY_NAME,
            MediaStore.Files.FileColumns.DATA,
            MediaStore.Files.FileColumns.SIZE,
            MediaStore.Files.FileColumns.DATE_MODIFIED
        )

        val selection = "${MediaStore.Files.FileColumns.MIME_TYPE} = ?"
        val selectionArgs = arrayOf("application/pdf")
        val sortOrder = "${MediaStore.Files.FileColumns.DATE_MODIFIED} DESC"

        val cursor: Cursor? = getApplication<Application>().contentResolver.query(
            collection, projection, selection, selectionArgs, sortOrder
        )

        cursor?.use {
            val idCol = it.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
            val nameCol = it.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DISPLAY_NAME)
            val pathCol = it.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DATA)
            val sizeCol = it.getColumnIndexOrThrow(MediaStore.Files.FileColumns.SIZE)
            val dateCol = it.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DATE_MODIFIED)

            while (it.moveToNext()) {
                val id = it.getLong(idCol)
                val name = it.getString(nameCol) ?: continue
                val path = it.getString(pathCol) ?: continue
                val size = it.getLong(sizeCol)
                val date = it.getLong(dateCol)
                val uri = ContentUris.withAppendedId(collection, id)

                pdfs.add(PdfFile(name, path, uri, size, date))
            }
        }

        return pdfs
    }
}