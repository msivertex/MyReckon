package com.example.data.firebase

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Safely compresses local custom profile avatar images into bounded JPEG Base64 strings
 * for Firestore profile sync and JSON/Drive backups, and decodes them back into
 * app-internal avatar files on restore.
 *
 * - Keeps Base64 payload well within Firestore's 1 MiB document limit (capped at 120 KB JPEG
 *   / <= 180,000 Base64 chars).
 * - Leaves preset (`preset:...`) and remote (`https://...`) avatar identifiers untouched.
 */
object AvatarSyncCodec {

    const val MAX_ENCODED_BYTES: Int = 120 * 1024 // 120 KB binary JPEG cap
    const val MAX_BASE64_CHARS: Int = 180_000     // Strictly below 200,000 rule limit
    const val MAX_DIMENSION_PX: Int = 256

    sealed interface EncodeResult {
        data class Encoded(val base64Jpeg: String, val byteCount: Int) : EncodeResult
        data object NotLocalFile : EncodeResult
        data object MissingFile : EncodeResult
        data class TooLarge(val byteCount: Int, val maxBytes: Int = MAX_ENCODED_BYTES) : EncodeResult
        data class DecodeError(val reason: String) : EncodeResult
    }

    fun isLocalAvatarPath(rawAvatarUrl: String): Boolean {
        val trimmed = rawAvatarUrl.trim()
        if (trimmed.isBlank()) return false
        if (trimmed.startsWith("preset:", ignoreCase = true)) return false
        if (trimmed.startsWith("https://", ignoreCase = true) || trimmed.startsWith("http://", ignoreCase = true)) {
            return false
        }
        return trimmed.startsWith("file://", ignoreCase = true) || trimmed.startsWith("/")
    }

    fun resolveLocalFile(rawAvatarUrl: String): File? {
        val trimmed = rawAvatarUrl.trim()
        if (!isLocalAvatarPath(trimmed)) return null
        val path = if (trimmed.startsWith("file://", ignoreCase = true)) {
            runCatching { Uri.parse(trimmed).path }.getOrNull()
                ?: trimmed.removePrefix("file://").removePrefix("FILE://")
        } else {
            trimmed
        }
        if (path.isBlank()) return null
        return File(path)
    }

    fun encodeLocalAvatarToBase64(
        rawAvatarUrl: String,
        maxEncodedBytes: Int = MAX_ENCODED_BYTES
    ): EncodeResult {
        if (!isLocalAvatarPath(rawAvatarUrl)) return EncodeResult.NotLocalFile
        val file = resolveLocalFile(rawAvatarUrl) ?: return EncodeResult.MissingFile
        if (!file.exists() || !file.isFile || file.length() <= 0L) {
            return EncodeResult.MissingFile
        }
        val effectiveMaxBytes = maxEncodedBytes.coerceIn(1, MAX_ENCODED_BYTES)

        // First try decoding & downscaling via Android BitmapFactory for clean, small JPEG output
        val bitmapEncoded = tryEncodeViaBitmap(file, effectiveMaxBytes)
        if (bitmapEncoded != null) return bitmapEncoded

        // Fallback for non-bitmap/minimal test environments: only if the raw file itself is already small
        val rawBytes = runCatching { file.readBytes() }.getOrElse { e ->
            return EncodeResult.DecodeError(e.message ?: "Unable to read avatar file")
        }
        if (rawBytes.isEmpty()) return EncodeResult.MissingFile
        if (rawBytes.size > effectiveMaxBytes) {
            return EncodeResult.TooLarge(byteCount = rawBytes.size, maxBytes = effectiveMaxBytes)
        }
        val b64 = encodeBase64(rawBytes)
        return if (b64.length <= MAX_BASE64_CHARS) {
            EncodeResult.Encoded(base64Jpeg = b64, byteCount = rawBytes.size)
        } else {
            EncodeResult.TooLarge(byteCount = rawBytes.size, maxBytes = effectiveMaxBytes)
        }
    }

    private fun tryEncodeViaBitmap(file: File, maxEncodedBytes: Int): EncodeResult? {
        return try {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, boundsOpts)
            val srcW = boundsOpts.outWidth
            val srcH = boundsOpts.outHeight
            if (srcW <= 0 || srcH <= 0) {
                return null
            }

            var sampleSize = 1
            while ((srcW / sampleSize) > MAX_DIMENSION_PX * 2 || (srcH / sampleSize) > MAX_DIMENSION_PX * 2) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = BitmapFactory.decodeFile(file.absolutePath, decodeOpts) ?: return null
            try {
                val dimensionSteps = listOf(MAX_DIMENSION_PX, 192, 128)
                val qualitySteps = listOf(82, 70, 56, 42)
                var lastSize = Int.MAX_VALUE

                for (targetMaxSide in dimensionSteps) {
                    val scaled = scaleBitmapDown(decoded, targetMaxSide)
                    try {
                        for (quality in qualitySteps) {
                            val out = ByteArrayOutputStream()
                            val ok = scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
                            if (!ok) continue
                            val bytes = out.toByteArray()
                            if (bytes.isEmpty()) continue
                            lastSize = bytes.size
                            if (bytes.size <= maxEncodedBytes) {
                                val b64 = encodeBase64(bytes)
                                if (b64.length <= MAX_BASE64_CHARS) {
                                    return EncodeResult.Encoded(base64Jpeg = b64, byteCount = bytes.size)
                                }
                            }
                        }
                    } finally {
                        if (scaled !== decoded) {
                            scaled.recycle()
                        }
                    }
                }
                EncodeResult.TooLarge(byteCount = lastSize, maxBytes = maxEncodedBytes)
            } finally {
                decoded.recycle()
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun scaleBitmapDown(source: Bitmap, maxSide: Int): Bitmap {
        val w = source.width
        val h = source.height
        val longest = max(w, h)
        if (longest <= maxSide || w <= 0 || h <= 0) return source
        val scale = maxSide.toFloat() / longest.toFloat()
        val dstW = (w * scale).roundToInt().coerceAtLeast(1)
        val dstH = (h * scale).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, dstW, dstH, true)
    }

    /**
     * Decodes a Base64 avatar image payload and saves it to the app's internal `files/avatars/`
     * directory, returning its `file://...` URI string ready to store in [UserPrefs].
     */
    fun restoreBase64AvatarToLocalFile(
        context: Context,
        base64Jpeg: String,
        filePrefix: String = "google_avatar_"
    ): String? {
        val cleaned = base64Jpeg.trim()
        if (cleaned.isBlank() || cleaned.length > MAX_BASE64_CHARS) return null
        val bytes = decodeBase64(cleaned) ?: return null
        if (bytes.isEmpty() || bytes.size > MAX_ENCODED_BYTES + 16_384) return null

        return runCatching {
            val avatarDir = File(context.filesDir, "avatars").apply { mkdirs() }
            avatarDir.listFiles()?.forEach { existing ->
                if (existing.isFile && existing.name.startsWith(filePrefix)) {
                    existing.delete()
                }
            }
            val destFile = File(avatarDir, "${filePrefix}synced_${System.currentTimeMillis()}.jpg")
            destFile.writeBytes(bytes)
            if (destFile.exists() && destFile.length() > 0L) {
                Uri.fromFile(destFile).toString()
            } else {
                null
            }
        }.getOrNull()
    }

    private fun encodeBase64(bytes: ByteArray): String {
        return try {
            Base64.encodeToString(bytes, Base64.NO_WRAP)
        } catch (_: Throwable) {
            java.util.Base64.getEncoder().encodeToString(bytes)
        }
    }

    private fun decodeBase64(encoded: String): ByteArray? {
        return try {
            Base64.decode(encoded, Base64.DEFAULT)
        } catch (_: Throwable) {
            runCatching { java.util.Base64.getDecoder().decode(encoded) }.getOrNull()
        }
    }
}
