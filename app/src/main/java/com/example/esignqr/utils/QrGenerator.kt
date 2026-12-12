package com.example.esignqr.utils

import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.journeyapps.barcodescanner.BarcodeEncoder

object QrGenerator {

    fun buildPayload(id: String, fullName: String): String {
        val encodedName = Uri.encode(fullName.trim())
        return "esignqr://sign?id=$id&name=$encodedName"
    }

    fun generateQrBitmap(payload: String, sizePx: Int = 512): Bitmap {
        val hints = mapOf(
            EncodeHintType.CHARACTER_SET to "UTF-8",
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
            EncodeHintType.MARGIN to 2
        )
        val bitMatrix = MultiFormatWriter().encode(
            payload,
            BarcodeFormat.QR_CODE,
            sizePx,
            sizePx,
            hints
        )
        val bitmap = BarcodeEncoder().createBitmap(bitMatrix)
        // Ensure crisp ARGB_8888 bitmap
        return bitmap.copy(Bitmap.Config.ARGB_8888, false).also {
            if (it != bitmap && !bitmap.isRecycled) {
                bitmap.recycle()
            }
        }
    }

    fun parseDisplayName(rawPayload: String): String? {
        return runCatching {
            val uri = Uri.parse(rawPayload)
            if (uri.scheme == "esignqr") {
                uri.getQueryParameter("name")
            } else {
                rawPayload.takeIf { it.isNotBlank() }
            }
        }.getOrNull()
    }
}
