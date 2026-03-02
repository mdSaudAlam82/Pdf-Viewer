package com.example.pdfviewer.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

sealed class ViewerUiState {
    object Loading : ViewerUiState()
    data class Success(val pageCount: Int) : ViewerUiState()
    data class Error(val message: String) : ViewerUiState()
}

class ViewerViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow<ViewerUiState>(ViewerUiState.Loading)
    val uiState: StateFlow<ViewerUiState> = _uiState

    private val _currentPage = MutableStateFlow(0)
    val currentPage: StateFlow<Int> = _currentPage

    private var pdfRenderer: PdfRenderer? = null
    private var parcelFileDescriptor: ParcelFileDescriptor? = null
    private val mutex = Mutex()
    private val pageCache = LinkedHashMap<Int, Bitmap>()
    private val maxCache = 8

    fun openPdf(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                _uiState.value = ViewerUiState.Loading
                parcelFileDescriptor = getApplication<Application>().contentResolver.openFileDescriptor(uri, "r")
                parcelFileDescriptor?.let {
                    pdfRenderer = PdfRenderer(it)
                    _uiState.value = ViewerUiState.Success(pdfRenderer!!.pageCount)
                }
            } catch (e: Exception) {
                _uiState.value = ViewerUiState.Error("Nahi khul paya")
            }
        }
    }

    suspend fun renderPage(pageIndex: Int, width: Int): Bitmap? {
        return withContext(Dispatchers.IO) {
            pageCache[pageIndex]?.let { return@withContext it }

            mutex.withLock {
                pageCache[pageIndex]?.let { return@withContext it }

                var page: PdfRenderer.Page? = null
                try {
                    val renderer = pdfRenderer ?: return@withContext null
                    if (pageIndex >= renderer.pageCount) return@withContext null

                    page = renderer.openPage(pageIndex)

                    val targetWidth = if (width > 0) width else 1080
                    val aspectRatio = page.height.toFloat() / page.width.toFloat()
                    val targetHeight = (targetWidth * aspectRatio).toInt()

                    val bitmap = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
                    val canvas = Canvas(bitmap)
                    canvas.drawColor(Color.WHITE)

                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                    if (pageCache.size >= maxCache) {
                        val oldest = pageCache.keys.first()
                        pageCache.remove(oldest)
                    }
                    pageCache[pageIndex] = bitmap
                    bitmap
                } catch (e: Exception) {
                    null
                } finally {
                    try { page?.close() } catch (e: Exception) {}
                }
            }
        }
    }

    // Type error fixed here (page: Int)
    fun setCurrentPage(page: Int) {
        _currentPage.value = page
    }

    override fun onCleared() {
        super.onCleared()
        viewModelScope.launch(Dispatchers.IO) {
            mutex.withLock {
                try {
                    pdfRenderer?.close()
                    parcelFileDescriptor?.close()
                    pageCache.clear()
                } catch (e: Exception) { }
            }
        }
    }
}