package com.example.esignqr.data

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

class SignatureRepository(private val context: Context) {

    private val prefs = context.getSharedPreferences("auto_ttd_qr_prefs", Context.MODE_PRIVATE)
    private val signaturesDir: File = File(context.filesDir, "signatures").apply {
        if (!exists()) mkdirs()
    }

    fun saveProfile(
        id: String,
        fullName: String,
        signatureBitmap: Bitmap,
        qrBitmap: Bitmap,
        qrPayload: String,
        inkColorHex: Long
    ): SignatureProfile {
        val sigFile = File(signaturesDir, "ttd_$id.png")
        FileOutputStream(sigFile).use { out ->
            signatureBitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }

        val qrFile = File(signaturesDir, "qr_$id.png")
        FileOutputStream(qrFile).use { out ->
            qrBitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }

        val profile = SignatureProfile(
            id = id,
            fullName = fullName,
            signaturePath = sigFile.absolutePath,
            qrPath = qrFile.absolutePath,
            qrPayload = qrPayload,
            inkColorHex = inkColorHex,
            createdAt = System.currentTimeMillis()
        )

        val current = getAllProfiles().filterNot { it.id == id }.toMutableList()
        current.add(0, profile)
        persistList(current)
        return profile
    }

    fun getAllProfiles(): List<SignatureProfile> {
        val raw = prefs.getString("profiles_json", "[]") ?: "[]"
        val arr = JSONArray(raw)
        val result = mutableListOf<SignatureProfile>()
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            result.add(
                SignatureProfile(
                    id = obj.getString("id"),
                    fullName = obj.getString("fullName"),
                    signaturePath = obj.getString("signaturePath"),
                    qrPath = obj.getString("qrPath"),
                    qrPayload = obj.getString("qrPayload"),
                    inkColorHex = obj.optLong("inkColorHex", 0xFF0F172AL),
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                )
            )
        }
        return result
    }

    fun findProfileByPayloadOrId(rawPayload: String): SignatureProfile? {
        val profiles = getAllProfiles()
        // Direct payload match
        profiles.firstOrNull { it.qrPayload == rawPayload }?.let { return it }

        // Parse esignqr://sign?id=...&name=...
        return runCatching {
            val uri = Uri.parse(rawPayload)
            val idParam = uri.getQueryParameter("id")
            val nameParam = uri.getQueryParameter("name")
            profiles.firstOrNull { it.id == idParam }
                ?: profiles.firstOrNull {
                    nameParam != null && it.fullName.equals(nameParam, ignoreCase = true)
                }
        }.getOrNull() ?: profiles.firstOrNull()
    }

    fun loadBitmap(path: String): Bitmap? {
        val file = File(path)
        return if (file.exists()) BitmapFactory.decodeFile(file.absolutePath) else null
    }

    fun deleteProfile(id: String) {
        val current = getAllProfiles()
        val target = current.firstOrNull { it.id == id }
        target?.let {
            File(it.signaturePath).delete()
            File(it.qrPath).delete()
        }
        persistList(current.filterNot { it.id == id })
    }

    fun saveBitmapToGallery(bitmap: Bitmap, fileName: String): Uri? {
        val resolver = context.contentResolver
        val contentValues = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, "$fileName.png")
            put(MediaStore.MediaColumns.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(
                    MediaStore.MediaColumns.RELATIVE_PATH,
                    "${Environment.DIRECTORY_PICTURES}/AutoTTDQR"
                )
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
        }

        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }

        val itemUri = resolver.insert(collection, contentValues) ?: return null
        return try {
            resolver.openOutputStream(itemUri)?.use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                contentValues.clear()
                contentValues.put(MediaStore.MediaColumns.IS_PENDING, 0)
                resolver.update(itemUri, contentValues, null, null)
            }
            itemUri
        } catch (e: Exception) {
            resolver.delete(itemUri, null, null)
            null
        }
    }

    private fun persistList(list: List<SignatureProfile>) {
        val arr = JSONArray()
        list.forEach { p ->
            arr.put(
                JSONObject().apply {
                    put("id", p.id)
                    put("fullName", p.fullName)
                    put("signaturePath", p.signaturePath)
                    put("qrPath", p.qrPath)
                    put("qrPayload", p.qrPayload)
                    put("inkColorHex", p.inkColorHex)
                    put("createdAt", p.createdAt)
                }
            )
        }
        prefs.edit().putString("profiles_json", arr.toString()).apply()
    }
}
