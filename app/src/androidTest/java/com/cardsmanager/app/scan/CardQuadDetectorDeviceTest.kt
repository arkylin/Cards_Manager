package com.cardsmanager.app.scan

import android.graphics.BitmapFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CardQuadDetectorDeviceTest {

    @Test
    fun detectsCardInJpegFixture() {
        val context = InstrumentationRegistry.getInstrumentation().context
        val bitmap = context.assets.open("ocr-card.jpg").use { input ->
            BitmapFactory.decodeStream(input)
        }
        assertNotNull(bitmap)
        val gray = GrayImages.fromBitmap(bitmap!!, 640)
        val result = CardQuadDetector.detect(gray) { line ->
            android.util.Log.e("CardDetect", line)
        }
        android.util.Log.e("CardDetect", "DEVICE_DETECTION=$result")
        assertNotNull(result)
    }
}
