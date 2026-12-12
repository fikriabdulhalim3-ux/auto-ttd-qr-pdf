package com.example.esignqr.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.io.FileOutputStream

data class SignaturePlacement(
    val normCenterX: Float = 0.78f,
    val normCenterY: Float = 0.85f,
    val widthFraction: Float = 0.28f,
    val rotationDegrees: Float = 0f
)

data class LoadedDocument(
    val uri: Uri,
    val displayName: String,
    val isPdf: Boolean,
    val pageCount: Int,
    val currentPageIndex: Int,
    val pageBitmap: Bitmap
)

object PdfAndImageHelper {

    fun isPdfUri(context: Context, uri: Uri): Boolean {
        val mime = context.contentResolver.getType(uri)
        if (mime == "application/pdf") return true
        return uri.toString().lowercase().endsWith(".pdf")
    }

    fun getDisplayName(context: Context, uri: Uri): String {
        val cursor = context.contentResolver.query(uri, null, null, null, null)
        cursor?.use {
            val nameIdx = it.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
            if (it.moveToFirst() && nameIdx >= 0) {
                return it.getString(nameIdx)
            }
        }
        return uri.lastPathSegment ?: "Dokumen"
    }

    /**
     * Opens a PDF (defaulting to the LAST page) or an EXIF-corrected Image.
     */
    fun openDocument(context: Context, uri: Uri, requestedPageIndex: Int? = null): LoadedDocument? {
        val isPdf = isPdfUri(context, uri)
        val name = getDisplayName(context, uri)

        return if (isPdf) {
            val pfd = copyUriToTempPfd(context, uri) ?: return null
            pfd.use { fd ->
                PdfRenderer(fd).use { renderer ->
                    val count = renderer.pageCount.coerceAtLeast(1)
                    // Default to last page automatically on initial open
                    val targetPage = (requestedPageIndex ?: (count - 1)).coerceIn(0, count - 1)
                    val bitmap = renderPdfPageInternal(renderer, targetPage, targetWidth = 1400)
                    LoadedDocument(
                        uri = uri,
                        displayName = name,
                        isPdf = true,
                        pageCount = count,
                        currentPageIndex = targetPage,
                        pageBitmap = bitmap
                    )
                }
            }
        } else {
            val bitmap = loadExifCorrectedBitmap(context, uri) ?: return null
            LoadedDocument(
                uri = uri,
                displayName = name,
                isPdf = false,
                pageCount = 1,
                currentPageIndex = 0,
                pageBitmap = bitmap
            )
        }
    }

    fun loadExifCorrectedBitmap(context: Context, uri: Uri): Bitmap? {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
        val options = BitmapFactory.Options().apply {
            inMutable = false
        }
        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) ?: return null

        val orientation = runCatching {
            bytes.inputStream().use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            }
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.preScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.preScale(-1f, 1f)
            }
            else -> return decoded
        }

        val rotated = Bitmap.createBitmap(
            decoded, 0, 0, decoded.width, decoded.height, matrix, true
        )
        if (rotated != decoded) decoded.recycle()
        return rotated
    }

    /**
     * Exports a brand-new PDF file containing all pages of the original PDF (or image)
     * with the signature stamped cleanly on targetPageIndex.
     */
    fun exportSignedPdf(
        context: Context,
        sourceUri: Uri,
        isPdf: Boolean,
        targetPageIndex: Int,
        signatureBitmap: Bitmap,
        placement: SignaturePlacement,
        outputUri: Uri
    ): Boolean {
        return try {
            val pdfDocument = PdfDocument()

            if (isPdf) {
                val pfd = copyUriToTempPfd(context, sourceUri) ?: return false
                pfd.use { fd ->
                    PdfRenderer(fd).use { renderer ->
                        for (index in 0 until renderer.pageCount) {
                            val renderedPage = renderPdfPageInternal(renderer, index, targetWidth = 1654)
                            val pageInfo = PdfDocument.PageInfo.Builder(
                                renderedPage.width,
                                renderedPage.height,
                                index + 1
                            ).create()
                            val page = pdfDocument.startPage(pageInfo)
                            page.canvas.drawBitmap(renderedPage, 0f, 0f, null)

                            if (index == targetPageIndex) {
                                drawSignatureOnCanvas(
                                    canvas = page.canvas,
                                    pageWidth = renderedPage.width.toFloat(),
                                    pageHeight = renderedPage.height.toFloat(),
                                    signatureBitmap = signatureBitmap,
                                    placement = placement
                                )
                            }
                            pdfDocument.finishPage(page)
                            renderedPage.recycle()
                        }
                    }
                }
            } else {
                val imageBitmap = loadExifCorrectedBitmap(context, sourceUri) ?: return false
                val pageInfo = PdfDocument.PageInfo.Builder(
                    imageBitmap.width,
                    imageBitmap.height,
                    1
                ).create()
                val page = pdfDocument.startPage(pageInfo)
                page.canvas.drawBitmap(imageBitmap, 0f, 0f, null)
                drawSignatureOnCanvas(
                    canvas = page.canvas,
                    pageWidth = imageBitmap.width.toFloat(),
                    pageHeight = imageBitmap.height.toFloat(),
                    signatureBitmap = signatureBitmap,
                    placement = placement
                )
                pdfDocument.finishPage(page)
                imageBitmap.recycle()
            }

            context.contentResolver.openOutputStream(outputUri)?.use { out ->
                pdfDocument.writeTo(out)
            }
            pdfDocument.close()
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    private fun drawSignatureOnCanvas(
        canvas: Canvas,
        pageWidth: Float,
        pageHeight: Float,
        signatureBitmap: Bitmap,
        placement: SignaturePlacement
    ) {
        val sigAspect = signatureBitmap.height.toFloat() / signatureBitmap.width.toFloat()
        val drawWidth = pageWidth * placement.widthFraction
        val drawHeight = drawWidth * sigAspect
        val cx = pageWidth * placement.normCenterX
        val cy = pageHeight * placement.normCenterY

        canvas.save()
        canvas.translate(cx, cy)
        canvas.rotate(placement.rotationDegrees)
        val matrix = Matrix().apply {
            val scaleX = drawWidth / signatureBitmap.width.toFloat()
            val scaleY = drawHeight / signatureBitmap.height.toFloat()
            postScale(scaleX, scaleY)
            postTranslate(-drawWidth / 2f, -drawHeight / 2f)
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(signatureBitmap, matrix, paint)
        canvas.restore()
    }

    private fun renderPdfPageInternal(
        renderer: PdfRenderer,
        pageIndex: Int,
        targetWidth: Int
    ): Bitmap {
        renderer.openPage(pageIndex).use { page ->
            val aspect = page.height.toFloat() / page.width.toFloat()
            val width = targetWidth.coerceAtLeast(page.width)
            val height = (width * aspect).toInt().coerceAtLeast(1)
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            canvas.drawColor(Color.WHITE)
            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            return bitmap
        }
    }

    private fun copyUriToTempPfd(context: Context, uri: Uri): ParcelFileDescriptor? {
        val tempFile = File(context.cacheDir, "temp_doc_${System.currentTimeMillis()}.pdf")
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(tempFile).use { output ->
                input.copyTo(output)
            }
        } ?: return null
        return ParcelFileDescriptor.open(tempFile, ParcelFileDescriptor.MODE_READ_ONLY)
    }
}
