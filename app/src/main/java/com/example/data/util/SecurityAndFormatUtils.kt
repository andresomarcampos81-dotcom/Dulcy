package com.example.data.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import com.google.firebase.Timestamp
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

private val usSymbols = DecimalFormatSymbols(Locale.US)
private val moneyFormat = DecimalFormat("#,##0.00", usSymbols)
private val qtyFormat = DecimalFormat("#,##0.##", usSymbols)
private val dateFormat = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.forLanguageTag("es-MX"))

fun formatMoney(amount: Double, currencySymbol: String): String {
    return "$currencySymbol${moneyFormat.format(amount)}"
}

fun formatQuantity(qty: Double): String {
    return qtyFormat.format(qty)
}

fun formatTimestamp(timestamp: Timestamp?): String {
    val date = (timestamp ?: Timestamp.now()).toDate()
    return dateFormat.format(date)
}

fun generatePinSalt(): String {
    val bytes = ByteArray(16)
    SecureRandom().nextBytes(bytes)
    return bytes.joinToString("") { "%02x".format(it) }
}

fun hashPin(salt: String, pin: String): String {
    val digest = MessageDigest.getInstance("SHA-256")
    val hashBytes = digest.digest("$salt:$pin".toByteArray(Charsets.UTF_8))
    return hashBytes.joinToString("") { "%02x".format(it) }
}

fun compressImageUriToBase64(context: Context, uri: Uri): String? {
    return try {
        val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOptions)
        }
        val maxDim = 240
        var inSampleSize = 1
        val height = boundsOptions.outHeight
        val width = boundsOptions.outWidth
        if (height > maxDim || width > maxDim) {
            val halfH = height / 2
            val halfW = width / 2
            while ((halfH / inSampleSize) >= maxDim && (halfW / inSampleSize) >= maxDim) {
                inSampleSize *= 2
            }
        }
        val decodeOptions = BitmapFactory.Options().apply { this.inSampleSize = inSampleSize }
        val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOptions)
        } ?: return null

        val side = min(decoded.width, decoded.height)
        val xOffset = max(0, (decoded.width - side) / 2)
        val yOffset = max(0, (decoded.height - side) / 2)
        val cropped = Bitmap.createBitmap(decoded, xOffset, yOffset, side, side)
        val scaled = Bitmap.createScaledBitmap(cropped, 200, 200, true)
        if (cropped != decoded) decoded.recycle()
        if (scaled != cropped) cropped.recycle()

        var quality = 72
        var bytes: ByteArray
        do {
            val baos = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, baos)
            bytes = baos.toByteArray()
            quality -= 10
        } while (bytes.size > 45_000 && quality >= 30)

        scaled.recycle()
        Base64.encodeToString(bytes, Base64.NO_WRAP)
    } catch (_: Exception) {
        null
    }
}

fun decodeBase64Bitmap(base64: String?): Bitmap? {
    if (base64.isNullOrBlank()) return null
    return try {
        val bytes = Base64.decode(base64, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    } catch (_: Exception) {
        null
    }
}
