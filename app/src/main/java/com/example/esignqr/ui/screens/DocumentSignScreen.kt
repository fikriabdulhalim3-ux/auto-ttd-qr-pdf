package com.example.esignqr.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.esignqr.utils.LoadedDocument
import com.example.esignqr.utils.PdfAndImageHelper
import com.example.esignqr.utils.SignaturePlacement
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentSignScreen(
    loadedDoc: LoadedDocument?,
    activeSignatureBitmap: Bitmap?,
    placement: SignaturePlacement,
    onDocumentPicked: (Uri) -> Unit,
    onPageChanged: (Int) -> Unit,
    onPlacementChanged: (SignaturePlacement) -> Unit,
    onOpenScanner: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var isExporting by remember { mutableStateOf(false) }

    val documentPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            onDocumentPicked(uri)
        }
    }

    val createPdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { outputUri: Uri? ->
        if (outputUri != null && loadedDoc != null && activeSignatureBitmap != null) {
            isExporting = true
            scope.launch {
                val success = withContext(Dispatchers.IO) {
                    PdfAndImageHelper.exportSignedPdf(
                        context = context,
                        sourceUri = loadedDoc.uri,
                        isPdf = loadedDoc.isPdf,
                        targetPageIndex = loadedDoc.currentPageIndex,
                        signatureBitmap = activeSignatureBitmap,
                        placement = placement,
                        outputUri = outputUri
                    )
                }
                isExporting = false
                Toast.makeText(
                    context,
                    if (success) "PDF bertanda tangan berhasil diekspor!" else "Gagal mengekspor PDF.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = loadedDoc?.displayName ?: "Pilih Dokumen",
                        maxLines = 1
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                    }
                },
                actions = {
                    TextButton(
                        onClick = {
                            documentPickerLauncher.launch(
                                arrayOf("application/pdf", "image/*")
                            )
                        }
                    ) {
                        Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Pilih File")
                    }
                }
            )
        },
        bottomBar = {
            Surface(tonalElevation = 3.dp) {
                Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                    if (loadedDoc != null && loadedDoc.isPdf && loadedDoc.pageCount > 1) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                enabled = loadedDoc.currentPageIndex > 0,
                                onClick = { onPageChanged(loadedDoc.currentPageIndex - 1) }
                            ) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Halaman Sebelumnya")
                            }
                            Text(
                                text = "Halaman ${loadedDoc.currentPageIndex + 1} / ${loadedDoc.pageCount}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            IconButton(
                                enabled = loadedDoc.currentPageIndex < loadedDoc.pageCount - 1,
                                onClick = { onPageChanged(loadedDoc.currentPageIndex + 1) }
                            ) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Halaman Berikutnya")
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onOpenScanner,
                            enabled = loadedDoc != null,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Scan QR -> TTD")
                        }

                        if (activeSignatureBitmap != null) {
                            IconButton(
                                onClick = {
                                    onPlacementChanged(SignaturePlacement())
                                }
                            ) {
                                Icon(Icons.Default.RestartAlt, contentDescription = "Reset Posisi")
                            }
                        }

                        Button(
                            onClick = {
                                val baseName = (loadedDoc?.displayName ?: "dokumen")
                                    .substringBeforeLast(".")
                                createPdfLauncher.launch("${baseName}_signed.pdf")
                            },
                            enabled = loadedDoc != null && activeSignatureBitmap != null && !isExporting,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondary
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isExporting) "Menyimpan..." else "Ekspor PDF")
                        }
                    }
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(Color(0xFFE2E8F0)),
            contentAlignment = Alignment.Center
        ) {
            if (loadedDoc == null) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(24.dp)
                ) {
                    Text(
                        "Belum ada dokumen yang dipilih",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "Pilih file PDF (otomatis membuka halaman terakhir) atau gambar dengan koreksi orientasi EXIF.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = {
                            documentPickerLauncher.launch(arrayOf("application/pdf", "image/*"))
                        }
                    ) {
                        Icon(Icons.Default.FolderOpen, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Pilih PDF / Gambar")
                    }
                }
            } else {
                val docAspect = loadedDoc.pageBitmap.width.toFloat() /
                    loadedDoc.pageBitmap.height.toFloat().coerceAtLeast(1f)

                Box(
                    modifier = Modifier
                        .padding(16.dp)
                        .aspectRatio(docAspect)
                        .fillMaxSize()
                        .background(Color.White)
                        .border(1.dp, Color(0xFFCBD5E1))
                        .clip(RoundedCornerShape(2.dp))
                        .onSizeChanged { canvasSize = it }
                ) {
                    Image(
                        bitmap = loadedDoc.pageBitmap.asImageBitmap(),
                        contentDescription = "Halaman Dokumen",
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier.fillMaxSize()
                    )

                    // Interactive Draggable, Pinch-Zoomable, Rotatable Signature Overlay
                    if (activeSignatureBitmap != null && canvasSize.width > 0 && canvasSize.height > 0) {
                        val sigAspect = activeSignatureBitmap.height.toFloat() /
                            activeSignatureBitmap.width.toFloat().coerceAtLeast(1f)
                        val sigWidthPx = canvasSize.width * placement.widthFraction
                        val sigHeightPx = sigWidthPx * sigAspect
                        val centerX = canvasSize.width * placement.normCenterX
                        val centerY = canvasSize.height * placement.normCenterY

                        Box(
                            modifier = Modifier
                                .offset {
                                    IntOffset(
                                        (centerX - sigWidthPx / 2f).roundToInt(),
                                        (centerY - sigHeightPx / 2f).roundToInt()
                                    )
                                }
                                .size(
                                    width = with(androidx.compose.ui.platform.LocalDensity.current) { sigWidthPx.toDp() },
                                    height = with(androidx.compose.ui.platform.LocalDensity.current) { sigHeightPx.toDp() }
                                )
                                .graphicsLayer {
                                    rotationZ = placement.rotationDegrees
                                }
                                .border(
                                    width = 1.dp,
                                    color = Color(0xFF0F766E).copy(alpha = 0.7f),
                                    shape = RoundedCornerShape(4.dp)
                                )
                                .pointerInput(canvasSize) {
                                    detectTransformGestures { _, pan, zoom, rotation ->
                                        val nextX = ((placement.normCenterX * canvasSize.width + pan.x) /
                                            canvasSize.width).coerceIn(0.05f, 0.95f)
                                        val nextY = ((placement.normCenterY * canvasSize.height + pan.y) /
                                            canvasSize.height).coerceIn(0.05f, 0.95f)
                                        val nextWidthFrac = (placement.widthFraction * zoom)
                                            .coerceIn(0.10f, 0.75f)
                                        val nextRot = placement.rotationDegrees + rotation

                                        onPlacementChanged(
                                            placement.copy(
                                                normCenterX = nextX,
                                                normCenterY = nextY,
                                                widthFraction = nextWidthFrac,
                                                rotationDegrees = nextRot
                                            )
                                        )
                                    }
                                }
                        ) {
                            Image(
                                bitmap = activeSignatureBitmap.asImageBitmap(),
                                contentDescription = "Tanda Tangan Aktif",
                                contentScale = ContentScale.FillBounds,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }
        }
    }
}
