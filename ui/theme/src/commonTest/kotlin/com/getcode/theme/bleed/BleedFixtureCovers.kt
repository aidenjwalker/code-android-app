package com.getcode.theme.bleed

/** What the iOS engine extracted from one synthetic cover. */
internal class ExtractionFixture(
    val name: String,
    val generator: String,
    val width: Int,
    val height: Int,
    val seed: Int,
    /** Whether the strip is sampled 1:1, where Android's box filter and Core Graphics agree exactly. */
    val exact: Boolean,
    val expected: DoubleArray,
) {
    val pixels: IntArray get() = BleedFixtureCovers.pixels(generator, width, height, seed)
}

/** A text style as iOS resolved it: RGBA in sRGB, and whether it is plus-lighter. */
internal class Style(val rgba: FloatArray, val vibrant: Boolean)

/** The palette iOS builds from [base] in one appearance with the named settings. */
internal class PaletteFixture(
    val name: String,
    val base: DoubleArray,
    val isDark: Boolean,
    val settings: String,
    val background: DoubleArray,
    val primaryText: FloatArray,
    val secondaryText: FloatArray,
    val bodyText: FloatArray,
    val secondaryStyle: Style,
    val tertiaryStyle: Style,
    val bodyStyle: Style,
    val controlSecondaryStyle: Style,
    val hairline: FloatArray,
    val controlTint: FloatArray,
    val controlLabel: FloatArray,
)

/**
 * The synthetic covers of `scripts/bleed-fixtures/main.swift`, pixel for pixel: the same integer-only
 * generators over the same LCG, so Kotlin reads exactly the pixels iOS did.
 */
internal object BleedFixtureCovers {

    /** The settings variants the fixtures were built with, by name. */
    val settings = mapOf(
        "default" to BleedSettings.Default,
        "flat" to BleedSettings(vibrantText = false),
        "punchy" to BleedSettings(
            saturation = 2.0,
            lightnessDark = 0.3,
            lightnessPull = 0.3,
            neutralWarmth = 0.0,
            vibrantOpacity = 0.45,
            saturationLight = 1.5,
            lightnessLight = 0.9,
            lightnessPullLight = 0.5,
            lightnessRangeLight = 0.85..0.95,
            chromaCeilingLight = 0.06,
        ),
    )

    /** ARGB pixels of [generator] at [width] × [height], row 0 at the top. */
    fun pixels(generator: String, width: Int, height: Int, seed: Int): IntArray {
        var state = seed
        fun next(): Int {
            state = state * 1664525 + 1013904223
            return state ushr 24
        }
        val pixels = IntArray(width * height)
        for (y in 0 until height) {
            for (x in 0 until width) {
                val n0 = next()
                val n1 = next()
                val n2 = next()
                val (r, g, b) = pixel(generator, x, y, width, height, n0, n1, n2)
                pixels[y * width + x] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
        return pixels
    }

    private fun pixel(generator: String, x: Int, y: Int, w: Int, h: Int, n0: Int, n1: Int, n2: Int): Triple<Int, Int, Int> =
        when (generator) {
            "solidTeal" -> Triple(32, 128, 140)
            "verticalSunset" -> Triple(
                40 + (230 - 40) * y / (h - 1),
                60 + (120 - 60) * y / (h - 1),
                160 + (40 - 160) * y / (h - 1),
            )
            "noisyForest" -> Triple(clamp(40 + n0 % 48 - 24), clamp(90 + n1 % 48 - 24), clamp(50 + n2 % 48 - 24))
            "grayStone" -> (128 + n0 % 17 - 8).let { Triple(it, it, it + 2) }
            "whitePlate" -> (n0 % 9 - 4).let { Triple(clamp(245 + it), clamp(244 + it), clamp(240 + it)) }
            "nightSky" -> if (n0 % 20 == 0) Triple(250, 250, 240) else Triple(8, 10, 22)
            "redBottomBand" -> if (y >= h - 6) Triple(200, 30, 40) else Triple(30, 40, 200)
            "centerSubject" -> if (x >= w / 3 && x < 2 * w / 3) Triple(230, 200, 40) else Triple(60, 60, 70)
            "threeStripes" -> when {
                x < w / 3 -> Triple(220, 40, 40)
                x < 2 * w / 3 -> Triple(40, 200, 60)
                else -> Triple(40, 60, 220)
            }
            "pinkNeon" -> Triple(255, 0, 200)
            else -> error("Unknown cover $generator")
        }

    private fun clamp(value: Int) = value.coerceIn(0, 255)
}
