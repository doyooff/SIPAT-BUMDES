package com.sipat.sipat.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.ByteArrayOutputStream

object BitmapUtils {
    /**
     * Mengompres gambar dari Uri menjadi ByteArray agar ukuran file lebih kecil sebelum diupload.
     * @param context Context aplikasi
     * @param uri Uri gambar asal
     * @param quality Kualitas kompresi (0-100), default 70
     * @return ByteArray hasil kompresi
     */
    fun compressImage(context: Context, uri: Uri, quality: Int = 70): ByteArray? {
        return try {
            val inputStream = context.contentResolver.openInputStream(uri)
            val originalBitmap = BitmapFactory.decodeStream(inputStream)
            inputStream?.close()

            if (originalBitmap == null) return null

            // Resize jika terlalu besar (opsional, untuk efisiensi lebih lanjut)
            val resizedBitmap = if (originalBitmap.width > 1080 || originalBitmap.height > 1080) {
                val scale = if (originalBitmap.width > originalBitmap.height) {
                    1080f / originalBitmap.width
                } else {
                    1080f / originalBitmap.height
                }
                Bitmap.createScaledBitmap(
                    originalBitmap,
                    (originalBitmap.width * scale).toInt(),
                    (originalBitmap.height * scale).toInt(),
                    true
                )
            } else {
                originalBitmap
            }

            val outputStream = ByteArrayOutputStream()
            resizedBitmap.compress(Bitmap.CompressFormat.JPEG, quality, outputStream)
            outputStream.toByteArray()
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }
}
