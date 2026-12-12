package com.example.esignqr

import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.*
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.esignqr.data.SignatureRepository
import com.example.esignqr.ui.screens.DocumentSignScreen
import com.example.esignqr.ui.screens.QrScannerScreen
import com.example.esignqr.ui.screens.SignatureSetupScreen
import com.example.esignqr.ui.theme.AutoTtdQrTheme
import com.example.esignqr.utils.LoadedDocument
import com.example.esignqr.utils.PdfAndImageHelper
import com.example.esignqr.utils.QrGenerator
import com.example.esignqr.utils.SignatureGenerator
import com.example.esignqr.utils.SignaturePlacement
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val repository = SignatureRepository(applicationContext)

        setContent {
            AutoTtdQrTheme {
                val navController = rememberNavController()
                val scope = rememberCoroutineScope()

                var loadedDoc by remember { mutableStateOf<LoadedDocument?>(null) }
                var activeSignatureBitmap by remember { mutableStateOf<Bitmap?>(null) }
                var placement by remember { mutableStateOf(SignaturePlacement()) }

                NavHost(navController = navController, startDestination = "setup") {
                    composable("setup") {
                        SignatureSetupScreen(
                            repository = repository,
                            onOpenDocumentFlow = { profile ->
                                if (profile != null) {
                                    activeSignatureBitmap = repository.loadBitmap(profile.signaturePath)
                                    placement = SignaturePlacement()
                                }
                                navController.navigate("document")
                            }
                        )
                    }

                    composable("document") {
                        DocumentSignScreen(
                            loadedDoc = loadedDoc,
                            activeSignatureBitmap = activeSignatureBitmap,
                            placement = placement,
                            onDocumentPicked = { uri: Uri ->
                                scope.launch {
                                    val doc = withContext(Dispatchers.IO) {
                                        PdfAndImageHelper.openDocument(applicationContext, uri, null)
                                    }
                                    if (doc != null) {
                                        loadedDoc = doc
                                    } else {
                                        Toast.makeText(
                                            applicationContext,
                                            "Tidak dapat membuka dokumen",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                            },
                            onPageChanged = { newPage ->
                                val currentUri = loadedDoc?.uri ?: return@DocumentSignScreen
                                scope.launch {
                                    val doc = withContext(Dispatchers.IO) {
                                        PdfAndImageHelper.openDocument(applicationContext, currentUri, newPage)
                                    }
                                    if (doc != null) {
                                        loadedDoc = doc
                                    }
                                }
                            },
                            onPlacementChanged = { updated ->
                                placement = updated
                            },
                            onOpenScanner = {
                                navController.navigate("scanner")
                            },
                            onBack = {
                                navController.popBackStack()
                            }
                        )
                    }

                    composable("scanner") {
                        QrScannerScreen(
                            onQrDetected = { rawQr ->
                                // Auto-resolve local saved signature or generate from QR payload
                                // Immediately place at bottom-right without any extra lock dialog
                                val matched = repository.findProfileByPayloadOrId(rawQr)
                                val resolvedBitmap = matched?.let {
                                    repository.loadBitmap(it.signaturePath)
                                } ?: QrGenerator.parseDisplayName(rawQr)?.let { parsedName ->
                                    SignatureGenerator.generateTransparentSignature(parsedName)
                                }

                                if (resolvedBitmap != null) {
                                    activeSignatureBitmap = resolvedBitmap
                                    placement = SignaturePlacement(
                                        normCenterX = 0.78f,
                                        normCenterY = 0.85f,
                                        widthFraction = 0.28f,
                                        rotationDegrees = 0f
                                    )
                                    Toast.makeText(
                                        applicationContext,
                                        "QR terbaca — TTD otomatis terpasang di pojok kanan bawah",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                } else {
                                    Toast.makeText(
                                        applicationContext,
                                        "QR tidak berisi data tanda tangan yang valid",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                                navController.popBackStack()
                            },
                            onBack = {
                                navController.popBackStack()
                            }
                        )
                    }
                }
            }
        }
    }
}
