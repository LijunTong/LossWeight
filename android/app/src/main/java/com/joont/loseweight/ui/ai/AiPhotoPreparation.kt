package com.joont.loseweight.ui.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import kotlin.math.max
import kotlin.math.roundToInt

internal enum class PhotoPrepareFailure { UNREADABLE, TOO_LARGE }

internal sealed interface PhotoPreparationResult {
    data class Ready(
        val preview: ImageBitmap,
        val base64: String,
        val mimeType: String,
    ) : PhotoPreparationResult

    data class Failed(val failure: PhotoPrepareFailure) : PhotoPreparationResult
}

internal const val AI_PHOTO_MAX_EDGE = 1600
internal const val AI_PHOTO_MAX_BASE64_CHARS = 3_000_000
private const val JPEG_QUALITY = 82

internal fun createPhotoCaptureFile(context: Context): File {
    val directory = File(context.cacheDir, "photos")
    if (!directory.exists()) directory.mkdirs()
    return File(directory, "photo_capture_${System.currentTimeMillis()}.jpg")
}

/**
 * 读取、纠正 EXIF 方向、缩到最长边 1600 px，再压成 JPEG 供视觉模型使用。
 * 只在内存中保留这一份重编码后的图片；返回值里的预览与请求体来自同一张图。
 */
internal suspend fun preparePhotoForAi(context: Context, uri: Uri): PhotoPreparationResult =
    withContext(Dispatchers.IO) {
        preparePhotoBlocking(context, uri)
    }

/** 把已压缩的预览顺时针旋转 90°；预览和待发送字节始终来自同一张图。 */
internal suspend fun rotatePreparedPhoto(base64: String): PhotoPreparationResult =
    withContext(Dispatchers.IO) {
        var source: Bitmap? = null
        var rotated: Bitmap? = null
        var handedOff = false
        try {
            val bytes = Base64.decode(base64, Base64.NO_WRAP)
            source = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                ?: return@withContext PhotoPreparationResult.Failed(PhotoPrepareFailure.UNREADABLE)
            val matrix = Matrix().apply { postRotate(90f) }
            rotated = Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
            if (rotated !== source) {
                source.recycle()
                source = null
            }
            var output = compressJpeg(rotated, JPEG_QUALITY)
            if (output.size > AI_PHOTO_MAX_BASE64_CHARS * 3 / 4) {
                val edge = max(rotated.width, rotated.height)
                if (edge > 1200) {
                    val ratio = 1200f / edge
                    val smaller = Bitmap.createScaledBitmap(
                        rotated,
                        max(1, (rotated.width * ratio).roundToInt()),
                        max(1, (rotated.height * ratio).roundToInt()),
                        true,
                    )
                    if (smaller !== rotated) rotated.recycle()
                    rotated = smaller
                    output = compressJpeg(rotated, 74)
                }
            }
            val encoded = Base64.encodeToString(output, Base64.NO_WRAP)
            if (encoded.length > AI_PHOTO_MAX_BASE64_CHARS) {
                return@withContext PhotoPreparationResult.Failed(PhotoPrepareFailure.TOO_LARGE)
            }
            val preview = rotated.asImageBitmap()
            handedOff = true
            PhotoPreparationResult.Ready(preview = preview, base64 = encoded, mimeType = "image/jpeg")
        } catch (_: IllegalArgumentException) {
            PhotoPreparationResult.Failed(PhotoPrepareFailure.UNREADABLE)
        } catch (_: OutOfMemoryError) {
            PhotoPreparationResult.Failed(PhotoPrepareFailure.UNREADABLE)
        } finally {
            if (source != null && !source.isRecycled) source.recycle()
            if (!handedOff && rotated != null && !rotated.isRecycled) rotated.recycle()
        }
    }

private fun preparePhotoBlocking(context: Context, uri: Uri): PhotoPreparationResult {
    var decoded: Bitmap? = null
    var resized: Bitmap? = null
    var handedOff = false
    try {
        decoded = decodeSampledOriented(context, uri)
            ?: return PhotoPreparationResult.Failed(PhotoPrepareFailure.UNREADABLE)
        val maxEdge = max(decoded.width, decoded.height)
        resized = if (maxEdge > AI_PHOTO_MAX_EDGE) {
            val ratio = AI_PHOTO_MAX_EDGE / maxEdge.toFloat()
            Bitmap.createScaledBitmap(
                decoded,
                max(1, (decoded.width * ratio).roundToInt()),
                max(1, (decoded.height * ratio).roundToInt()),
                true,
            )
        } else {
            decoded
        }
        var bytes = compressJpeg(resized, JPEG_QUALITY)
        if (bytes.size > AI_PHOTO_MAX_BASE64_CHARS * 3 / 4) {
            val smallerEdge = max(resized.width, resized.height)
            val smallerRatio = minOf(1f, 1200f / smallerEdge)
            val retry = Bitmap.createScaledBitmap(
                resized,
                max(1, (resized.width * smallerRatio).roundToInt()),
                max(1, (resized.height * smallerRatio).roundToInt()),
                true,
            )
            if (retry !== resized) {
                if (resized !== decoded) resized.recycle()
                resized = retry
            }
            bytes = compressJpeg(resized, 74)
        }
        val base64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
        if (base64.length > AI_PHOTO_MAX_BASE64_CHARS) {
            return PhotoPreparationResult.Failed(PhotoPrepareFailure.TOO_LARGE)
        }
        handedOff = true
        return PhotoPreparationResult.Ready(
            preview = resized.asImageBitmap(),
            base64 = base64,
            mimeType = "image/jpeg",
        )
    } catch (_: IOException) {
        return PhotoPreparationResult.Failed(PhotoPrepareFailure.UNREADABLE)
    } catch (_: SecurityException) {
        return PhotoPreparationResult.Failed(PhotoPrepareFailure.UNREADABLE)
    } catch (_: IllegalArgumentException) {
        return PhotoPreparationResult.Failed(PhotoPrepareFailure.UNREADABLE)
    } catch (_: OutOfMemoryError) {
        return PhotoPreparationResult.Failed(PhotoPrepareFailure.UNREADABLE)
    } finally {
        if (!handedOff) {
            if (resized != null && resized !== decoded && !resized.isRecycled) resized.recycle()
            if (decoded != null && !decoded.isRecycled) decoded.recycle()
        } else if (decoded != null && resized !== decoded && !decoded.isRecycled) {
            decoded.recycle()
        }
    }
}

private fun decodeSampledOriented(context: Context, uri: Uri): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    // 只探测尺寸时 decodeStream 固定返回 null，不能拿它的返回值判断流是否打开。
    val boundsStream = context.contentResolver.openInputStream(uri) ?: return null
    boundsStream.use { stream -> BitmapFactory.decodeStream(stream, null, bounds) }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

    var sample = 1
    val maxDimension = max(bounds.outWidth, bounds.outHeight)
    while (maxDimension / (sample * 2) >= AI_PHOTO_MAX_EDGE) sample *= 2
    val options = BitmapFactory.Options().apply { inSampleSize = sample }
    val source = context.contentResolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, options)
    } ?: return null

    val orientation = try {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            ExifInterface(stream).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
        } ?: ExifInterface.ORIENTATION_NORMAL
    } catch (_: IOException) {
        ExifInterface.ORIENTATION_NORMAL
    } catch (_: RuntimeException) {
        ExifInterface.ORIENTATION_NORMAL
    }
    return applyExifOrientation(source, orientation)
}

private fun applyExifOrientation(source: Bitmap, orientation: Int): Bitmap {
    val matrix = Matrix()
    when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
        ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
        ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(270f)
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
        ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.setScale(1f, -1f)
        ExifInterface.ORIENTATION_TRANSPOSE -> {
            matrix.setRotate(90f)
            matrix.postScale(-1f, 1f)
        }
        ExifInterface.ORIENTATION_TRANSVERSE -> {
            matrix.setRotate(-90f)
            matrix.postScale(-1f, 1f)
        }
        else -> return source
    }
    return try {
        val adjusted = Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
        if (adjusted !== source) source.recycle()
        adjusted
    } catch (_: IllegalArgumentException) {
        source
    } catch (_: OutOfMemoryError) {
        source
    }
}

private fun compressJpeg(bitmap: Bitmap, quality: Int): ByteArray {
    val output = ByteArrayOutputStream()
    if (!bitmap.compress(Bitmap.CompressFormat.JPEG, quality, output)) {
        throw IOException("JPEG compression failed")
    }
    return output.toByteArray()
}
