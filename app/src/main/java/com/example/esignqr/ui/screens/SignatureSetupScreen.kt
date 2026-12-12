package com.example.esignqr.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.esignqr.data.SignatureProfile
import com.example.esignqr.data.SignatureRepository
import com.example.esignqr.utils.QrGenerator
import com.example.esignqr.utils.SignatureGenerator
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SignatureSetupScreen(
    repository: SignatureRepository,
    onOpenDocumentFlow: (SignatureProfile?) -> Unit
) {
    val context = LocalContext.current
    var fullName by remember { mutableStateOf("") }
    var selectedInkHex by remember { mutableStateOf(0xFF0F172AL) }
    var previewSignature by remember { mutableStateOf<Bitmap?>(null) }
    var previewQr by remember { mutableStateOf<Bitmap?>(null) }
    var activeId by remember { mutableStateOf(UUID.randomUUID().toString().take(8)) }
    var savedProfiles by remember { mutableStateOf(repository.getAllProfiles()) }

    val inkOptions = listOf(
        "Hitam Tinta" to 0xFF0F172AL,
        "Biru Dokumen" to 0xFF1D4ED8L,
        "Hijau Resmi" to 0xFF0F766EL
    )

    val writePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted && previewSignature != null && previewQr != null) {
            val safeName = fullName.trim().replace(" ", "_")
            repository.saveBitmapToGallery(previewSignature!!, "TTD_$safeName")
            repository.saveBitmapToGallery(previewQr!!, "QR_$safeName")
            Toast.makeText(context, "Disimpan ke Pictures/AutoTTDQR", Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(fullName, selectedInkHex) {
        if (fullName.trim().length >= 2) {
            previewSignature = SignatureGenerator.generateTransparentSignature(
                fullName = fullName,
                inkColor = selectedInkHex.toInt()
            )
            val payload = QrGenerator.buildPayload(activeId, fullName)
            previewQr = QrGenerator.generateQrBitmap(payload)
        } else {
            previewSignature = null
            previewQr = null
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Auto TTD QR PDF", fontWeight = FontWeight.Bold) },
                actions = {
                    TextButton(onClick = { onOpenDocumentFlow(savedProfiles.firstOrNull()) }) {
                        Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Buka Dokumen")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Text(
                    text = "1. Buat Tanda Tangan & QR Code",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it },
                    label = { Text("Nama Lengkap") },
                    placeholder = { Text("Contoh: Budi Santoso, S.Kom") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    inkOptions.forEach { (label, hex) ->
                        FilterChip(
                            selected = selectedInkHex == hex,
                            onClick = { selectedInkHex = hex },
                            label = { Text(label) },
                            leadingIcon = if (selectedInkHex == hex) {
                                { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            } else null
                        )
                    }
                }
            }

            if (previewSignature != null && previewQr != null) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text("Pratinjau TTD Transparan", style = MaterialTheme.typography.labelMedium)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(140.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFFF1F5F9)),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    bitmap = previewSignature!!.asImageBitmap(),
                                    contentDescription = "Pratinjau Tanda Tangan",
                                    modifier = Modifier.fillMaxSize().padding(8.dp)
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                Image(
                                    bitmap = previewQr!!.asImageBitmap(),
                                    contentDescription = "QR Code Tanda Tangan",
                                    modifier = Modifier
                                        .size(104.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = {
                                            val payload = QrGenerator.buildPayload(activeId, fullName)
                                            val saved = repository.saveProfile(
                                                id = activeId,
                                                fullName = fullName.trim(),
                                                signatureBitmap = previewSignature!!,
                                                qrBitmap = previewQr!!,
                                                qrPayload = payload,
                                                inkColorHex = selectedInkHex
                                            )
                                            savedProfiles = repository.getAllProfiles()
                                            activeId = UUID.randomUUID().toString().take(8)
                                            Toast.makeText(
                                                context,
                                                "TTD & QR tersimpan lokal untuk ${saved.fullName}",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Simpan Lokal")
                                    }

                                    OutlinedButton(
                                        onClick = {
                                            val needsLegacyPerm = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
                                                ContextCompat.checkSelfPermission(
                                                    context,
                                                    Manifest.permission.WRITE_EXTERNAL_STORAGE
                                                ) != PackageManager.PERMISSION_GRANTED
                                            if (needsLegacyPerm) {
                                                writePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                                            } else {
                                                val safeName = fullName.trim().replace(" ", "_")
                                                repository.saveBitmapToGallery(previewSignature!!, "TTD_$safeName")
                                                repository.saveBitmapToGallery(previewQr!!, "QR_$safeName")
                                                Toast.makeText(
                                                    context,
                                                    "Tersimpan di Galeri (Pictures/AutoTTDQR)",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Simpan ke Galeri")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Tanda Tangan Tersimpan (${savedProfiles.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (savedProfiles.isEmpty()) {
                item {
                    Text(
                        text = "Belum ada tanda tangan lokal. Masukkan nama di atas lalu klik Simpan Lokal.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(savedProfiles, key = { it.id }) { profile ->
                    val sigThumb = remember(profile.signaturePath) {
                        repository.loadBitmap(profile.signaturePath)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
                            .background(Color.White)
                            .clickable { onOpenDocumentFlow(profile) }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (sigThumb != null) {
                            Image(
                                bitmap = sigThumb.asImageBitmap(),
                                contentDescription = profile.fullName,
                                modifier = Modifier
                                    .width(96.dp)
                                    .height(48.dp)
                                    .background(Color(0xFFF8FAFC), RoundedCornerShape(6.dp))
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(profile.fullName, fontWeight = FontWeight.Medium)
                            Text(
                                "Ketuk untuk tanda tangan dokumen",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(onClick = {
                            repository.deleteProfile(profile.id)
                            savedProfiles = repository.getAllProfiles()
                        }) {
                            Icon(Icons.Default.Delete, contentDescription = "Hapus")
                        }
                    }
                }
            }
        }
    }
}
