package com.example.shotbrain.data.ocr

import android.graphics.Bitmap
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ImageLoaderTest {

    @Test
    fun loadBitmap_decodesRealPngAfterBoundsPass() = runTest {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val tempFile = File.createTempFile("shotbrain_img_test", ".png", context.cacheDir)
        try {
            val source = Bitmap.createBitmap(120, 240, Bitmap.Config.ARGB_8888)
            tempFile.outputStream().use { out ->
                source.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            source.recycle()

            val loaded = ImageLoader(context).loadBitmap(Uri.fromFile(tempFile))
            assertNotNull("loadBitmap must not return null after inJustDecodeBounds pass", loaded)
            assertEquals(120, loaded?.width)
            assertEquals(240, loaded?.height)
            loaded?.recycle()
        } finally {
            tempFile.delete()
        }
    }
}
