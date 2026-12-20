package com.example.core

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

enum class CompressionPreset(
    val labelBn: String,
    val maxDimensionPx: Int,
    val targetMaxBytes: Int,
    val startQuality: Int,
    val minQuality: Int
) {
    ULTRA("আল্ট্রা ছোট (~70KB)", 720, 75 * 1024, 65, 22),
    BALANCED("ব্যালান্সড (~150KB)", 1080, 155 * 1024, 78, 35),
    CLEAR("পরিষ্কার (~300KB)", 1440, 310 * 1024, 86, 48)
}

data class CompressedImageResult(
    val bitmap: Bitmap,
    val bytes: ByteArray,
    val mimeType: String,
    val extension: String,
    val width: Int,
    val height: Int,
    val originalBytes: Long,
    val compressedBytes: Long,
    val qualityUsed: Int
) {
    val savingsPercent: Int
        get() {
            if (originalBytes <= 0L) return 0
            val saved = ((originalBytes - compressedBytes).toDouble() / originalBytes.toDouble()) * 100.0
            return saved.roundToInt().coerceIn(0, 99)
        }
}

data class VideoInspectionResult(
    val originalBytes: Long,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val bitrateBps: Long,
    val estimated480pBytes: Long,
    val estimated360pBytes: Long,
    val compressedThumbnail: CompressedImageResult?
)

object MediaCompressor {

    fun formatBytes(bytes: Long): String = when {
        bytes >= 1024L * 1024L -> String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
        bytes >= 1024L -> String.format(Locale.US, "%.0f KB", bytes / 1024.0)
        else -> "$bytes B"
    }

    fun formatDuration(ms: Long): String {
        val totalSec = (ms / 1000L).coerceAtLeast(0L)
        val min = totalSec / 60L
        val sec = totalSec % 60L
        return String.format(Locale.US, "%d:%02d", min, sec)
    }

    private fun queryFileSize(context: Context, uri: Uri): Long {
        var size = 0L
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (idx >= 0 && !cursor.isNull(idx)) size = cursor.getLong(idx)
                }
            }
        }
        if (size <= 0L) {
            runCatching {
                context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                    if (afd.length > 0) size = afd.length
                }
            }
        }
        return size
    }

    suspend fun compressImage(
        context: Context,
        uri: Uri,
        preset: CompressionPreset = CompressionPreset.ULTRA
    ): Result<CompressedImageResult> = withContext(Dispatchers.IO) {
        runCatching {
            val originalBytes = queryFileSize(context, uri)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                ?: error("ছবি পড়া যায়নি।")

            val srcW = bounds.outWidth.coerceAtLeast(1)
            val srcH = bounds.outHeight.coerceAtLeast(1)
            var sampleSize = 1
            while (max(srcW, srcH) / (sampleSize * 2) >= preset.maxDimensionPx) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val rawBitmap = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOpts)
            } ?: error("ছবি ডিকোড করা যায়নি।")

            val result = compressBitmapInternal(rawBitmap, originalBytes, preset)
            if (rawBitmap != result.bitmap) {
                rawBitmap.recycle()
            }
            result
        }
    }

    private fun compressBitmapInternal(
        source: Bitmap,
        originalBytes: Long,
        preset: CompressionPreset
    ): CompressedImageResult {
        val largest = max(source.width, source.height)
        val scaled = if (largest > preset.maxDimensionPx) {
            val ratio = preset.maxDimensionPx.toFloat() / largest.toFloat()
            val nw = (source.width * ratio).roundToInt().coerceAtLeast(1)
            val nh = (source.height * ratio).roundToInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(source, nw, nh, true)
        } else {
            source
        }

        val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            @Suppress("DEPRECATION")
            Bitmap.CompressFormat.WEBP
        }
        val mime = "image/webp"
        val ext = "webp"

        var quality = preset.startQuality
        var bytes = ByteArray(0)
        val out = ByteArrayOutputStream()
        while (quality >= preset.minQuality) {
            out.reset()
            scaled.compress(format, quality, out)
            bytes = out.toByteArray()
            if (bytes.size <= preset.targetMaxBytes || quality == preset.minQuality) {
                break
            }
            quality = (quality - 10).coerceAtLeast(preset.minQuality)
        }

        val finalBitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: scaled
        return CompressedImageResult(
            bitmap = finalBitmap,
            bytes = bytes,
            mimeType = mime,
            extension = ext,
            width = finalBitmap.width,
            height = finalBitmap.height,
            originalBytes = if (originalBytes > 0) originalBytes else bytes.size.toLong(),
            compressedBytes = bytes.size.toLong(),
            qualityUsed = quality
        )
    }

    suspend fun inspectVideo(context: Context, uri: Uri): Result<VideoInspectionResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                val originalBytes = queryFileSize(context, uri)
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(context, uri)
                    val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                    val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
                    val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
                    val bitrate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toLongOrNull() ?: 0L
                    val durationSec = (durationMs / 1000.0).coerceAtLeast(1.0)

                    // Estimated output size at compact web bitrates (480p ~550kbps, 360p ~320kbps + 64kbps audio)
                    val est480 = ((550_000 + 64_000) / 8.0 * durationSec).toLong()
                    val est360 = ((320_000 + 64_000) / 8.0 * durationSec).toLong()

                    val frame = runCatching {
                        retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    }.getOrNull()
                    val thumb = frame?.let {
                        val c = compressBitmapInternal(it, 0L, CompressionPreset.ULTRA)
                        it.recycle()
                        c
                    }

                    VideoInspectionResult(
                        originalBytes = originalBytes,
                        durationMs = durationMs,
                        width = width,
                        height = height,
                        bitrateBps = bitrate,
                        estimated480pBytes = est480.coerceAtMost(originalBytes.takeIf { it > 0 } ?: est480),
                        estimated360pBytes = est360.coerceAtMost(originalBytes.takeIf { it > 0 } ?: est360),
                        compressedThumbnail = thumb
                    )
                } finally {
                    runCatching { retriever.release() }
                }
            }
        }

    suspend fun saveCompressedImageToGallery(
        context: Context,
        result: CompressedImageResult,
        fileNamePrefix: String = "hs_compressed"
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val fileName = "${fileNamePrefix}_${System.currentTimeMillis()}.${result.extension}"
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, result.mimeType)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/HossainSobuj")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val resolver = context.contentResolver
            val inserted = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("গ্যালারিতে সেভ করা যায়নি।")
            resolver.openOutputStream(inserted)?.use { out ->
                out.write(result.bytes)
            } ?: error("ফাইল লেখা যায়নি।")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(inserted, values, null, null)
            }
            "Pictures/HossainSobuj/$fileName"
        }
    }
}
