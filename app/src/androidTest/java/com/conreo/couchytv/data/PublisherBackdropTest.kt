package com.conreo.couchytv.data

import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PublisherBackdropTest {
    @Test fun rotatesTheSameListingWithoutWritingArtworkCopies() = runBlocking(Dispatchers.IO) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val fixtures = Files.createTempDirectory(context.cacheDir.toPath(), "backdrop-test").toFile()
        fun image(name: String, color: Int): Uri {
            val bitmap = Bitmap.createBitmap(1920, 1080, Bitmap.Config.ARGB_8888)
            bitmap.eraseColor(color)
            val file = File(fixtures, name)
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bitmap.recycle()
            return Uri.fromFile(file)
        }

        try {
            val program = AppPreviewProgram(listOf(image("one.png", Color.RED), image("two.png", Color.BLUE)), null, null)
            val publisher = fixtures.name
            TopShelfArtwork.updateFeed(context, publisher, TopShelfArtwork.beginFeedRead(), listOf(program))
            val first = requireNotNull(TopShelfArtwork.loadSlide(context, publisher, program, null, round = 0))
            val next = requireNotNull(TopShelfArtwork.loadSlide(context, publisher, program, null, round = 1))
            val repeated = requireNotNull(TopShelfArtwork.loadSlide(context, publisher, program, null, round = 2))
            assertTrue(first.canRotate)
            assertTrue(next.canRotate)
            assertEquals(Color.RED, first.bitmap.getPixel(0, 0))
            assertEquals(Color.BLUE, next.bitmap.getPixel(0, 0))
            assertEquals(Color.RED, repeated.bitmap.getPixel(0, 0))
            assertFalse(File(context.cacheDir, "top-shelf-artwork").walk().any { it.isFile })
        } finally {
            fixtures.deleteRecursively()
        }
    }
}
