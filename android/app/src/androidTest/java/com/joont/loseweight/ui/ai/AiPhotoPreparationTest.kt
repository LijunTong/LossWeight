package com.joont.loseweight.ui.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import android.util.Base64
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.FileOutputStream

class AiPhotoPreparationTest {
    private val context: Context
        get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun jpegWithReadableBoundsProducesPreviewAndRequestBody() = runBlocking {
        val file = File(context.cacheDir, "ai_photo_preparation_test.jpg")
        val source = Bitmap.createBitmap(320, 240, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(source)
        canvas.drawColor(Color.WHITE)
        canvas.drawRect(40f, 40f, 280f, 200f, Paint().apply { color = Color.BLACK })
        try {
            FileOutputStream(file).use { output ->
                assertTrue(source.compress(Bitmap.CompressFormat.JPEG, 90, output))
            }
        } finally {
            source.recycle()
        }

        try {
            val result = preparePhotoForAi(context, Uri.fromFile(file))
            val ready = result as? PhotoPreparationResult.Ready
                ?: error("可读的 JPEG 必须进入预览，实际为 $result")
            assertEquals(320, ready.preview.width)
            assertEquals(240, ready.preview.height)
            assertEquals("image/jpeg", ready.mimeType)
            val bytes = Base64.decode(ready.base64, Base64.NO_WRAP)
            assertEquals(0xFF, bytes[0].toInt() and 0xFF)
            assertEquals(0xD8, bytes[1].toInt() and 0xFF)
        } finally {
            file.delete()
        }
    }

    @Test
    fun unreadableBytesStillReportUnreadable() = runBlocking {
        val file = File(context.cacheDir, "ai_photo_unreadable_test.jpg")
        file.writeBytes(byteArrayOf(1, 2, 3, 4))
        try {
            val result = preparePhotoForAi(context, Uri.fromFile(file))
            assertEquals(
                PhotoPreparationResult.Failed(PhotoPrepareFailure.UNREADABLE),
                result,
            )
        } finally {
            file.delete()
        }
    }
}
