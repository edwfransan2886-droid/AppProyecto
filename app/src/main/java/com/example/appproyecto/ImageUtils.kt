package com.example.appproyecto

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.util.Base64
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

object ImageUtils {

    private const val MAX_DIMENSION = 1024
    private const val JPEG_QUALITY = 85

    suspend fun processAndOptimizeImage(rawBytes: ByteArray): String = withContext(Dispatchers.Default) {
        // 1) Leer solo el tamaño y decodificar ya reducida (mucho menos trabajo que la foto completa)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
        var sample = 1
        val mayor = maxOf(bounds.outWidth, bounds.outHeight)
        while (mayor / (sample * 2) >= MAX_DIMENSION) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }

        var bitmap = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, opts)
            ?: throw IllegalArgumentException("No se pudo decodificar la foto capturada.")

        // 2) Ajustar a 1024 px como máximo (mismo detalle que antes para la IA)
        val width = bitmap.width
        val height = bitmap.height
        if (width > MAX_DIMENSION || height > MAX_DIMENSION) {
            val ratio = width.toFloat() / height.toFloat()
            val (newWidth, newHeight) = if (width > height) {
                MAX_DIMENSION to (MAX_DIMENSION / ratio).toInt()
            } else {
                (MAX_DIMENSION * ratio).toInt() to MAX_DIMENSION
            }
            bitmap = Bitmap.createScaledBitmap(bitmap, newWidth, newHeight, true)
        }

        // 3) Rotar después de achicar (rotar una imagen pequeña es mucho más rápido)
        val rotation = getExifRotation(rawBytes)
        if (rotation != 0) {
            val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
            bitmap = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        }

        val outputStream = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, outputStream)
        Base64.encodeToString(outputStream.toByteArray(), Base64.NO_WRAP)
    }

    private fun getExifRotation(bytes: ByteArray): Int {
        return try {
            val exifInterface = ExifInterface(ByteArrayInputStream(bytes))
            when (exifInterface.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90
                ExifInterface.ORIENTATION_ROTATE_180 -> 180
                ExifInterface.ORIENTATION_ROTATE_270 -> 270
                else -> 0
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            0
        }
    }
}
