package com.example.data.export

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.data.model.InvoiceRecord
import com.example.data.model.PresentationType
import com.example.data.model.StoreConfig
import com.example.data.util.formatMoney
import com.example.data.util.formatQuantity
import com.example.data.util.formatTimestamp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

object InvoiceExportService {

    private const val CARAMEL_HEX = 0xFFB85D19.toInt()
    private const val CREAM_HEADER_HEX = 0xFFFAF0E1.toInt()
    private const val CREAM_BG_HEX = 0xFFFFFDF9.toInt()
    private const val COCOA_HEX = 0xFF2E1A11.toInt()
    private const val MUTED_HEX = 0xFF6B4F41.toInt()
    private const val LINE_HEX = 0xFFE5D3BF.toInt()
    private const val PISTACHIO_HEX = 0xFF2E7D52.toInt()

    suspend fun generatePdfFile(
        context: Context,
        store: StoreConfig,
        invoice: InvoiceRecord
    ): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "invoices").apply { mkdirs() }
        val file = File(dir, "${invoice.invoiceNumber}.pdf")

        val pdf = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val margin = 36f
        val contentWidth = pageWidth - margin * 2

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = CARAMEL_HEX
            textSize = 20f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COCOA_HEX
            textSize = 11f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COCOA_HEX
            textSize = 10f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = MUTED_HEX
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val monoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COCOA_HEX
            textSize = 10f
            typeface = Typeface.MONOSPACE
            textAlign = Paint.Align.RIGHT
        }
        val monoBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = PISTACHIO_HEX
            textSize = 13f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = LINE_HEX
            strokeWidth = 1f
        }

        var pageNum = 1
        var pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
        var page = pdf.startPage(pageInfo)
        var canvas = page.canvas

        fun drawHeader(c: Canvas): Float {
            fillPaint.color = CREAM_HEADER_HEX
            c.drawRoundRect(RectF(margin, margin, pageWidth - margin, margin + 78f), 8f, 8f, fillPaint)
            c.drawRoundRect(RectF(margin, margin, pageWidth - margin, margin + 78f), 8f, 8f, strokePaint)

            c.drawText(store.storeName, margin + 14f, margin + 28f, titlePaint)
            if (store.storeAddress.isNotBlank()) {
                c.drawText(store.storeAddress.take(65), margin + 14f, margin + 45f, mutedPaint)
            }
            if (store.storePhone.isNotBlank()) {
                c.drawText("Tel: ${store.storePhone}", margin + 14f, margin + 60f, mutedPaint)
            }

            val rightX = pageWidth - margin - 14f
            val rightBold = Paint(boldPaint).apply { textAlign = Paint.Align.RIGHT; color = CARAMEL_HEX; textSize = 13f }
            val rightMuted = Paint(mutedPaint).apply { textAlign = Paint.Align.RIGHT }
            c.drawText("FACTURA ${invoice.invoiceNumber}", rightX, margin + 28f, rightBold)
            c.drawText(formatTimestamp(invoice.createdAt), rightX, margin + 45f, rightMuted)
            c.drawText("Atendió: ${invoice.staffName}", rightX, margin + 60f, rightMuted)

            var y = margin + 96f
            c.drawText("CLIENTE: ${invoice.clientName}", margin + 4f, y, boldPaint)
            y += 15f
            val addr = invoice.clientAddress.ifBlank { "Sin dirección registrada" }
            c.drawText("DIRECCIÓN: ${addr.take(85)}", margin + 4f, y, bodyPaint)
            y += 18f
            return y
        }

        fun drawTableHeader(c: Canvas, startY: Float): Float {
            fillPaint.color = CARAMEL_HEX
            c.drawRect(margin, startY, pageWidth - margin, startY + 22f, fillPaint)
            val thPaint = Paint(boldPaint).apply { color = Color.WHITE; textSize = 9.5f }
            val thRight = Paint(thPaint).apply { textAlign = Paint.Align.RIGHT }

            c.drawText("PRODUCTO", margin + 8f, startY + 15f, thPaint)
            c.drawText("PRES.", margin + contentWidth * 0.45f, startY + 15f, thPaint)
            c.drawText("CANT.", margin + contentWidth * 0.66f, startY + 15f, thRight)
            c.drawText("P. UNIT", margin + contentWidth * 0.82f, startY + 15f, thRight)
            c.drawText("TOTAL", pageWidth - margin - 8f, startY + 15f, thRight)
            return startY + 22f
        }

        var y = drawHeader(canvas)
        y = drawTableHeader(canvas, y)

        invoice.items.forEachIndexed { idx, item ->
            if (y > pageHeight - 130f) {
                pdf.finishPage(page)
                pageNum += 1
                pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
                page = pdf.startPage(pageInfo)
                canvas = page.canvas
                y = drawHeader(canvas)
                y = drawTableHeader(canvas, y)
            }

            if (idx % 2 == 1) {
                fillPaint.color = CREAM_HEADER_HEX
                canvas.drawRect(margin, y, pageWidth - margin, y + 22f, fillPaint)
            }
            canvas.drawLine(margin, y + 22f, pageWidth - margin, y + 22f, strokePaint)

            val presLabel = PresentationType.fromRaw(item.presentation).label
            canvas.drawText(item.productName.take(32), margin + 8f, y + 15f, bodyPaint)
            canvas.drawText(presLabel, margin + contentWidth * 0.45f, y + 15f, mutedPaint)
            canvas.drawText(formatQuantity(item.quantity), margin + contentWidth * 0.66f, y + 15f, monoPaint)
            canvas.drawText(formatMoney(item.unitPrice, invoice.currencySymbol), margin + contentWidth * 0.82f, y + 15f, monoPaint)
            canvas.drawText(formatMoney(item.lineTotal, invoice.currencySymbol), pageWidth - margin - 8f, y + 15f, monoPaint)
            y += 22f
        }

        y += 16f
        val totalsBoxLeft = pageWidth - margin - 210f
        fillPaint.color = CREAM_HEADER_HEX
        val boxHeight = if (invoice.taxRatePercent > 0.0) 76f else 56f
        canvas.drawRoundRect(RectF(totalsBoxLeft, y, pageWidth - margin, y + boxHeight), 8f, 8f, fillPaint)
        canvas.drawRoundRect(RectF(totalsBoxLeft, y, pageWidth - margin, y + boxHeight), 8f, 8f, strokePaint)

        var ty = y + 20f
        canvas.drawText("Subtotal:", totalsBoxLeft + 12f, ty, bodyPaint)
        canvas.drawText(formatMoney(invoice.subtotal, invoice.currencySymbol), pageWidth - margin - 12f, ty, monoPaint)
        if (invoice.taxRatePercent > 0.0) {
            ty += 18f
            canvas.drawText("Impuesto (${formatQuantity(invoice.taxRatePercent)}%):", totalsBoxLeft + 12f, ty, bodyPaint)
            canvas.drawText(formatMoney(invoice.taxAmount, invoice.currencySymbol), pageWidth - margin - 12f, ty, monoPaint)
        }
        ty += 22f
        val totalLabelPaint = Paint(boldPaint).apply { color = PISTACHIO_HEX; textSize = 12f }
        canvas.drawText("TOTAL:", totalsBoxLeft + 12f, ty, totalLabelPaint)
        canvas.drawText(formatMoney(invoice.grandTotal, invoice.currencySymbol), pageWidth - margin - 12f, ty, monoBoldPaint)

        if (!invoice.notes.isNullOrBlank()) {
            canvas.drawText("Notas: ${invoice.notes.take(70)}", margin + 4f, y + 20f, mutedPaint)
        }
        canvas.drawText("Gracias por su preferencia · ${store.storeName}", margin + 4f, pageHeight - margin, mutedPaint)

        pdf.finishPage(page)
        FileOutputStream(file).use { out -> pdf.writeTo(out) }
        pdf.close()
        file
    }

    suspend fun generatePngFile(
        context: Context,
        store: StoreConfig,
        invoice: InvoiceRecord
    ): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "invoices").apply { mkdirs() }
        val file = File(dir, "${invoice.invoiceNumber}.png")

        val width = 1080
        val margin = 52f
        val contentWidth = width - margin * 2
        val rowHeight = 56f
        val headerHeight = 270f
        val tableHeaderHeight = 54f
        val footerHeight = 250f
        val totalHeight = (headerHeight + tableHeaderHeight + (invoice.items.size * rowHeight) + footerHeight).toInt().coerceAtLeast(700)

        val bitmap = Bitmap.createBitmap(width, totalHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(CREAM_BG_HEX)

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = LINE_HEX
            strokeWidth = 2f
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = CARAMEL_HEX
            textSize = 42f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COCOA_HEX
            textSize = 24f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COCOA_HEX
            textSize = 22f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = MUTED_HEX
            textSize = 20f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val monoRight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COCOA_HEX
            textSize = 22f
            typeface = Typeface.MONOSPACE
            textAlign = Paint.Align.RIGHT
        }

        // Store card header
        fillPaint.color = CREAM_HEADER_HEX
        canvas.drawRoundRect(RectF(margin, margin, width - margin, margin + 150f), 18f, 18f, fillPaint)
        canvas.drawRoundRect(RectF(margin, margin, width - margin, margin + 150f), 18f, 18f, strokePaint)

        canvas.drawText(store.storeName.take(26), margin + 28f, margin + 62f, titlePaint)
        if (store.storeAddress.isNotBlank()) {
            canvas.drawText(store.storeAddress.take(44), margin + 28f, margin + 98f, mutedPaint)
        }
        if (store.storePhone.isNotBlank()) {
            canvas.drawText("Tel: ${store.storePhone}", margin + 28f, margin + 128f, mutedPaint)
        }

        val rightX = width - margin - 28f
        val folioPaint = Paint(boldPaint).apply { color = CARAMEL_HEX; textAlign = Paint.Align.RIGHT; textSize = 28f }
        val rightMuted = Paint(mutedPaint).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText(invoice.invoiceNumber, rightX, margin + 56f, folioPaint)
        canvas.drawText(formatTimestamp(invoice.createdAt), rightX, margin + 94f, rightMuted)
        canvas.drawText("Atendió: ${invoice.staffName}", rightX, margin + 126f, rightMuted)

        var y = margin + 190f
        canvas.drawText("Cliente: ${invoice.clientName}", margin + 8f, y, boldPaint)
        y += 32f
        canvas.drawText("Dirección: ${invoice.clientAddress.ifBlank { "Sin dirección" }.take(60)}", margin + 8f, y, bodyPaint)
        y += 36f

        // Table Header
        fillPaint.color = CARAMEL_HEX
        canvas.drawRoundRect(RectF(margin, y, width - margin, y + tableHeaderHeight), 10f, 10f, fillPaint)
        val thPaint = Paint(boldPaint).apply { color = Color.WHITE; textSize = 20f }
        val thRight = Paint(thPaint).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText("PRODUCTO", margin + 16f, y + 34f, thPaint)
        canvas.drawText("PRES.", margin + contentWidth * 0.44f, y + 34f, thPaint)
        canvas.drawText("CANT.", margin + contentWidth * 0.65f, y + 34f, thRight)
        canvas.drawText("PRECIO", margin + contentWidth * 0.82f, y + 34f, thRight)
        canvas.drawText("TOTAL", width - margin - 16f, y + 34f, thRight)
        y += tableHeaderHeight

        invoice.items.forEachIndexed { idx, item ->
            if (idx % 2 == 1) {
                fillPaint.color = CREAM_HEADER_HEX
                canvas.drawRect(margin, y, width - margin, y + rowHeight, fillPaint)
            }
            canvas.drawLine(margin, y + rowHeight, width - margin, y + rowHeight, strokePaint)
            val pres = PresentationType.fromRaw(item.presentation).label
            canvas.drawText(item.productName.take(22), margin + 16f, y + 36f, bodyPaint)
            canvas.drawText(pres, margin + contentWidth * 0.44f, y + 36f, mutedPaint)
            canvas.drawText(formatQuantity(item.quantity), margin + contentWidth * 0.65f, y + 36f, monoRight)
            canvas.drawText(formatMoney(item.unitPrice, invoice.currencySymbol), margin + contentWidth * 0.82f, y + 36f, monoRight)
            canvas.drawText(formatMoney(item.lineTotal, invoice.currencySymbol), width - margin - 16f, y + 36f, monoRight)
            y += rowHeight
        }

        y += 28f
        val boxLeft = width - margin - 430f
        val boxH = if (invoice.taxRatePercent > 0.0) 148f else 110f
        fillPaint.color = CREAM_HEADER_HEX
        canvas.drawRoundRect(RectF(boxLeft, y, width - margin, y + boxH), 14f, 14f, fillPaint)
        canvas.drawRoundRect(RectF(boxLeft, y, width - margin, y + boxH), 14f, 14f, strokePaint)

        var ty = y + 40f
        canvas.drawText("Subtotal:", boxLeft + 24f, ty, bodyPaint)
        canvas.drawText(formatMoney(invoice.subtotal, invoice.currencySymbol), width - margin - 24f, ty, monoRight)
        if (invoice.taxRatePercent > 0.0) {
            ty += 36f
            canvas.drawText("Impuesto (${formatQuantity(invoice.taxRatePercent)}%):", boxLeft + 24f, ty, bodyPaint)
            canvas.drawText(formatMoney(invoice.taxAmount, invoice.currencySymbol), width - margin - 24f, ty, monoRight)
        }
        ty += 44f
        val grandLabel = Paint(boldPaint).apply { color = PISTACHIO_HEX; textSize = 26f }
        val grandVal = Paint(monoRight).apply {
            color = PISTACHIO_HEX
            textSize = 28f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        canvas.drawText("TOTAL:", boxLeft + 24f, ty, grandLabel)
        canvas.drawText(formatMoney(invoice.grandTotal, invoice.currencySymbol), width - margin - 24f, ty, grandVal)

        canvas.drawText("Gracias por su compra · ${store.storeName}", margin + 8f, totalHeight - 32f, mutedPaint)

        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
        }
        bitmap.recycle()
        file
    }

    suspend fun savePdfToDownloads(
        context: Context,
        pdfFile: File,
        displayName: String
    ): Result<Uri> = withContext(Dispatchers.IO) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, "$displayName.pdf")
                    put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/MiDulceria")
                }
                val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: throw IllegalStateException("No se pudo guardar el PDF en Descargas.")
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    pdfFile.inputStream().use { input -> input.copyTo(out) }
                }
                Result.success(uri)
            } else {
                val destDir = File(context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS), "MiDulceria").apply { mkdirs() }
                val destFile = File(destDir, "$displayName.pdf")
                pdfFile.copyTo(destFile, overwrite = true)
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pdfFile)
                Result.success(uri)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun savePngToPictures(
        context: Context,
        pngFile: File,
        displayName: String
    ): Result<Uri> = withContext(Dispatchers.IO) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, "$displayName.png")
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/MiDulceria")
                }
                val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: throw IllegalStateException("No se pudo guardar la imagen PNG.")
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    pngFile.inputStream().use { input -> input.copyTo(out) }
                }
                Result.success(uri)
            } else {
                val destDir = File(context.getExternalFilesDir(Environment.DIRECTORY_PICTURES), "MiDulceria").apply { mkdirs() }
                val destFile = File(destDir, "$displayName.png")
                pngFile.copyTo(destFile, overwrite = true)
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pngFile)
                Result.success(uri)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun launchShareIntent(context: Context, file: File, mimeType: String, title: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, title))
    }
}
