package com.example.pdfviewer.ui.viewer

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.example.pdfviewer.viewmodel.ViewerUiState
import com.example.pdfviewer.viewmodel.ViewerViewModel
import kotlinx.coroutines.isActive
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ViewerScreen(
    uriString: String,
    navController: NavController,
    viewModel: ViewerViewModel = viewModel()
) {
    val decodedUri = URLDecoder.decode(uriString, StandardCharsets.UTF_8.toString())
    val uiState by viewModel.uiState.collectAsState()
    val currentPage by viewModel.currentPage.collectAsState()

    var fullScreenPageIndex by remember { mutableStateOf<Int?>(null) }

    BackHandler(enabled = fullScreenPageIndex != null) {
        fullScreenPageIndex = null
    }

    LaunchedEffect(decodedUri) {
        viewModel.openPdf(Uri.parse(decodedUri))
    }

    Scaffold(
        topBar = {
            // <-- YAHAN FIX HAI: Top Bar tabhi dikhegi jab Full Screen band ho -->
            if (fullScreenPageIndex == null) {
                TopAppBar(
                    title = {
                        Column {
                            Text("PDF Viewer", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                            if (uiState is ViewerUiState.Success) {
                                Text("Page ${currentPage + 1}", fontSize = 12.sp, color = Color.Gray)
                            }
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = { navController.popBackStack() }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                )
            }
        }
    ) { padding ->
        // Agar full screen hai, toh padding 0 ho jayegi taaki pure screen par faile
        val currentPadding = if (fullScreenPageIndex != null) PaddingValues(0.dp) else padding

        Box(modifier = Modifier.fillMaxSize().background(Color(0xFF2B2B2B))) {

            when (uiState) {
                is ViewerUiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize().padding(currentPadding), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                is ViewerUiState.Success -> {
                    val pageCount = (uiState as ViewerUiState.Success).pageCount
                    val listState = rememberLazyListState()

                    LaunchedEffect(listState.firstVisibleItemIndex) {
                        viewModel.setCurrentPage(listState.firstVisibleItemIndex)
                    }

                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize().padding(currentPadding),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = if (fullScreenPageIndex == null) PaddingValues(8.dp) else PaddingValues(0.dp)
                    ) {
                        items(pageCount) { index ->
                            PdfPageItem(
                                pageIndex = index,
                                viewModel = viewModel,
                                onClick = { fullScreenPageIndex = index }
                            )
                        }
                    }
                }
                is ViewerUiState.Error -> {
                    Box(modifier = Modifier.fillMaxSize().padding(currentPadding), contentAlignment = Alignment.Center) {
                        Text((uiState as ViewerUiState.Error).message, color = Color.Red)
                    }
                }
            }

            // Full Screen Overlay
            if (fullScreenPageIndex != null) {
                FullScreenZoomView(
                    pageIndex = fullScreenPageIndex!!,
                    viewModel = viewModel,
                    onClose = { fullScreenPageIndex = null }
                )
            }
        }
    }
}

@Composable
fun PdfPageItem(pageIndex: Int, viewModel: ViewerViewModel, onClick: () -> Unit) {
    var bitmap by remember(pageIndex) { mutableStateOf<Bitmap?>(null) }
    val context = LocalContext.current
    val screenWidth = context.resources.displayMetrics.widthPixels

    LaunchedEffect(pageIndex) {
        val result = viewModel.renderPage(pageIndex, screenWidth)
        if (isActive) bitmap = result
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 400.dp)
            .background(Color.White, RoundedCornerShape(4.dp))
            .clip(RoundedCornerShape(4.dp))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap!!.asImageBitmap(),
                contentDescription = "PDF Page",
                modifier = Modifier.fillMaxWidth(),
                contentScale = ContentScale.FillWidth
            )
        } else {
            CircularProgressIndicator(modifier = Modifier.size(32.dp))
        }
    }
}

@Composable
fun FullScreenZoomView(pageIndex: Int, viewModel: ViewerViewModel, onClose: () -> Unit) {
    var bitmap by remember(pageIndex) { mutableStateOf<Bitmap?>(null) }
    var scale by remember { mutableStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    val context = LocalContext.current
    val screenWidth = context.resources.displayMetrics.widthPixels

    LaunchedEffect(pageIndex) {
        val result = viewModel.renderPage(pageIndex, screenWidth)
        if (isActive) bitmap = result
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap!!.asImageBitmap(),
                contentDescription = "Zoomed PDF Page",
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onDoubleTap = {
                                scale = 1f
                                offset = Offset.Zero
                            }
                        )
                    }
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            scale = (scale * zoom).coerceIn(1f, 5f)
                            if (scale > 1f) {
                                val maxX = (size.width * (scale - 1)) / 2
                                val maxY = (size.height * (scale - 1)) / 2
                                offset = Offset(
                                    x = (offset.x + pan.x).coerceIn(-maxX, maxX),
                                    y = (offset.y + pan.y).coerceIn(-maxY, maxY)
                                )
                            } else {
                                offset = Offset.Zero
                            }
                        }
                    }
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                    },
                contentScale = ContentScale.Fit
            )
        } else {
            CircularProgressIndicator(
                modifier = Modifier.align(Alignment.Center),
                color = Color.White
            )
        }

        // Close Button (Thoda aur modern aur safe area mein)
        IconButton(
            onClick = onClose,
            modifier = Modifier
                .align(Alignment.TopEnd)
                // Upar se extra margin taaki battery icon ke niche aaye (Agar transparent status bar ho)
                .padding(top = 40.dp, end = 16.dp)
                .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(50))
        ) {
            Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
        }
    }
}