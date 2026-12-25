package com.joont.loseweight.ui.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import androidx.compose.ui.graphics.asAndroidBitmap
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
internal const val AI_CHAT_THUMB_MAX_EDGE = 480
private const val JPEG_QUALITY = 82
private const val AI_PHOTO_PREVIEW_JPEG_QUALITY = 82
private const val AI_PHOTO_PREVIEW_MAX_BYTES = 512 * 1024

internal fun createPhotoCaptureFile(context: Context): File {
    val directory = File(context.cacheDir, "photos")
    if (!directory.exists()) directory.mkdirs()
    return File(directory, "photo_capture_${System.currentTimeMillis()}.jpg")
}

/** 聊天记录只保留小尺寸缩略图，避免整个 1600 px 预览长期占用内存。 */
internal fun photoChatThumbnail(preview: ImageBitmap): ImageBitmap {
    val source = preview.asAndroidBitmap()
    val maxEdge = max(source.width, source.height)
    if (maxEdge <= AI_CHAT_THUMB_MAX_EDGE) return preview
    val ratio = AI_CHAT_THUMB_MAX_EDGE / maxEdge.toFloat()
    return Bitmap.createScaledBitmap(
        source,
        max(1, (source.width * ratio).roundToInt()),
        max(1, (source.height * ratio).roundToInt()),
        true,
    ).asImageBitmap()
}

/** 聊天记录持久化用的 480 px 预览；不带原图与 EXIF。 */
internal fun encodeChatPhotoPreviewJpeg(preview: ImageBitmap): ByteArray? = try {
    val output = ByteArrayOutputStream()
    val thumbnail = photoChatThumbnail(preview)
    if (!thumbnail.asAndroidBitmap().compress(Bitmap.CompressFormat.JPEG, AI_PHOTO_PREVIEW_JPEG_QUALITY, output)) {
        null
    } else {
        output.toByteArray().takeIf { it.isNotEmpty() && it.size <= AI_PHOTO_PREVIEW_MAX_BYTES }
    }
} catch (_: Exception) {
    null
} catch (_: OutOfMemoryError) {
    null
}

/** 读取聊天记录持久化预览；尺寸或体积异常的文件按损坏处理，不保留空图。 */
internal fun decodeChatPhotoPreviewJpeg(bytes: ByteArray): ImageBitmap? {
    if (bytes.isEmpty() || bytes.size > AI_PHOTO_PREVIEW_MAX_BYTES) return null
    return try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth !in 1..AI_CHAT_THUMB_MAX_EDGE || bounds.outHeight !in 1..AI_CHAT_THUMB_MAX_EDGE) {
            return null
        }
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
        if (bitmap.width !in 1..AI_CHAT_THUMB_MAX_EDGE || bitmap.height !in 1..AI_CHAT_THUMB_MAX_EDGE) {
            bitmap.recycle()
            null
        } else {
            bitmap.asImageBitmap()
        }
    } catch (_: Exception) {
        null
    } catch (_: OutOfMemoryError) {
        null
    }
}

/**
 * 读取、纠正 EXIF 方向、缩到最长边 1600 px，再压成 JPEG 供视觉模型使用。
 * 只在内存中保留这一份重编码后的图片；返回值里的预览与请求体来自同一张图。
 */
internal suspend fun preparePhotoForAi(context: Context, uri: Uri): PhotoPreparationResult =
    withContext(Dispatchers.IO) {
        preparePhotoBlocking(context, uri)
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
