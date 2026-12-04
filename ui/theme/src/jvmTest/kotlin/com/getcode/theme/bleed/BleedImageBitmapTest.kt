package com.getcode.theme.bleed

import androidx.compose.ui.graphics.toComposeImageBitmap
import java.awt.image.BufferedImage
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue

/** The desktop path: a Skia-backed `ImageBitmap` extracts the colour iOS extracts. */
class BleedImageBitmapTest {

    @Test
    fun `a desktop bitmap extracts the colour iOS extracts`() {
        for (fixture in BleedFixtures.extractions) {
            val image = BufferedImage(fixture.width, fixture.height, BufferedImage.TYPE_INT_ARGB)
            image.setRGB(0, 0, fixture.width, fixture.height, fixture.pixels, 0, fixture.width)
            val actual = BleedColorExtractor.extractBlocking(image.toComposeImageBitmap())!!
            val tolerance = if (fixture.exact) 1e-9 else 0.008
            val near = abs(actual.red - fixture.expected[0]) <= tolerance &&
                abs(actual.green - fixture.expected[1]) <= tolerance &&
                abs(actual.blue - fixture.expected[2]) <= tolerance
            assertTrue(near, "${fixture.name}: $actual, iOS ${fixture.expected.toList()}")
        }
    }
}
