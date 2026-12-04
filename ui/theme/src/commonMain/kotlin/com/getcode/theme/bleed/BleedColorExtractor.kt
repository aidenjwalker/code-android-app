package com.getcode.theme.bleed

import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Extracts the Bleed colour of an image: the colour of its bottom edge, so a gradient from the image
 * into that colour reads as the image continuing.
 *
 * Area-samples the bottom strip into a 48 px wide grid, weights pixels toward the bottom edge and the
 * horizontal centre, then takes the dominant k-means cluster in OKLab. Same constants and maths as
 * iOS's `BleedColorExtractor`; pure apart from reading the bitmap.
 */
internal object BleedColorExtractor {

    /** The fraction of the image's height, from the bottom edge, that is sampled. */
    private const val SAMPLE_FRACTION = 0.26

    /** The width of the grid the strip is clustered in. */
    private const val SAMPLE_WIDTH = 48

    /** Source rows read from the bitmap at a time, so a large cover never sits in memory as one array. */
    private const val ROWS_PER_READ = 16

    /** The Bleed colour of [image], read off the main thread. */
    suspend fun extract(image: ImageBitmap): BleedRgb? = withContext(Dispatchers.Default) {
        extractBlocking(image)
    }

    /** The Bleed colour of [image] on the calling thread. */
    fun extractBlocking(image: ImageBitmap): BleedRgb? {
        if (image.width <= 0 || image.height <= 0) return null
        val readable = image.readable()
        val geometry = Geometry(readable.width, readable.height)
        val buffer = IntArray(readable.width * min(ROWS_PER_READ, geometry.stripHeight))
        val grid = geometry.resample { firstRow, rowCount ->
            readable.readPixels(buffer, startX = 0, startY = firstRow, width = readable.width, height = rowCount)
            buffer
        }
        return extract(grid, geometry.sampleHeight)
    }

    /**
     * The Bleed colour of an image given as ARGB [pixels] ([width] × [height], row 0 at the top), as
     * `ImageBitmap.readPixels` returns them.
     */
    fun extract(pixels: IntArray, width: Int, height: Int): BleedRgb? {
        if (width <= 0 || height <= 0 || pixels.size < width * height) return null
        val geometry = Geometry(width, height)
        val rows = IntArray(width * min(ROWS_PER_READ, geometry.stripHeight))
        val grid = geometry.resample { firstRow, rowCount ->
            pixels.copyInto(rows, startIndex = firstRow * width, endIndex = (firstRow + rowCount) * width)
            rows
        }
        return extract(grid, geometry.sampleHeight)
    }

    // region Sampling

    /** The strip of an image and the grid it is sampled into. */
    private class Geometry(val width: Int, val height: Int) {
        val stripHeight = max(1, (height * SAMPLE_FRACTION).roundToInt())
        val stripTop = height - stripHeight
        val sampleHeight = (SAMPLE_WIDTH.toDouble() * stripHeight / width).roundToInt().coerceIn(4, 24)

        /**
         * Box-filters the strip into a [SAMPLE_WIDTH] × [sampleHeight] grid of gamma-encoded RGB
         * (0…255), compositing translucent pixels over black as iOS's opaque context does. [read]
         * returns `rowCount` source rows from `firstRow`, packed at the start of the array. At 1:1
         * this copies the pixels exactly.
         */
        fun resample(read: (firstRow: Int, rowCount: Int) -> IntArray): DoubleArray {
            val columns = spans(width, SAMPLE_WIDTH)
            val rows = spans(stripHeight, sampleHeight)
            val grid = DoubleArray(SAMPLE_WIDTH * sampleHeight * 3)
            val line = DoubleArray(SAMPLE_WIDTH * 3)
            var chunkStart = 0
            while (chunkStart < stripHeight) {
                val chunkRows = min(ROWS_PER_READ, stripHeight - chunkStart)
                val chunk = read(stripTop + chunkStart, chunkRows)
                for (localRow in 0 until chunkRows) {
                    val sourceRow = chunkStart + localRow
                    line.fill(0.0)
                    for (column in 0 until SAMPLE_WIDTH) {
                        columns[column].forEach { source, weight ->
                            val argb = chunk[localRow * width + source]
                            val alpha = (argb ushr 24 and 0xFF) / 255.0
                            line[column * 3] += (argb ushr 16 and 0xFF) * alpha * weight
                            line[column * 3 + 1] += (argb ushr 8 and 0xFF) * alpha * weight
                            line[column * 3 + 2] += (argb and 0xFF) * alpha * weight
                        }
                    }
                    for (row in 0 until sampleHeight) {
                        val weight = rows[row].weightOf(sourceRow)
                        if (weight == 0.0) continue
                        val offset = row * SAMPLE_WIDTH * 3
                        for (index in line.indices) grid[offset + index] += line[index] * weight
                    }
                }
                chunkStart += chunkRows
            }
            return grid
        }
    }

    /** The source pixels one destination pixel covers, with each one's share of it (summing to 1). */
    private class Span(val sources: IntArray, val weights: DoubleArray) {
        inline fun forEach(action: (source: Int, weight: Double) -> Unit) {
            for (index in sources.indices) action(sources[index], weights[index])
        }

        fun weightOf(source: Int): Double {
            for (index in sources.indices) if (sources[index] == source) return weights[index]
            return 0.0
        }
    }

    /** Area-weighted spans mapping [sourceLength] pixels onto [targetLength]. */
    private fun spans(sourceLength: Int, targetLength: Int): Array<Span> {
        val scale = sourceLength.toDouble() / targetLength
        return Array(targetLength) { target ->
            val start = target * scale
            val end = start + scale
            val first = floor(start).toInt()
            val last = min(sourceLength - 1, ceil(end).toInt() - 1)
            val sources = (first..max(first, last)).toList().toIntArray()
            val weights = DoubleArray(sources.size) { index ->
                val source = sources[index]
                (min(end, source + 1.0) - max(start, source.toDouble())).coerceAtLeast(0.0) / scale
            }
            Span(sources, weights)
        }
    }

    // endregion

    // region Clustering

    private fun extract(grid: DoubleArray, height: Int): BleedRgb? {
        val count = SAMPLE_WIDTH * height
        val red = DoubleArray(count)
        val green = DoubleArray(count)
        val blue = DoubleArray(count)
        val weights = DoubleArray(count)
        for (row in 0 until height) {
            // Row 0 is the top of the strip; weight grows toward the image's bottom edge.
            val vertical = if (height > 1) row.toDouble() / (height - 1) else 1.0
            val rowWeight = 0.3 + 0.7 * vertical.pow(1.6)
            for (column in 0 until SAMPLE_WIDTH) {
                val horizontal = column.toDouble() / (SAMPLE_WIDTH - 1)
                val columnWeight = 0.35 + 0.65 * (1 - abs(horizontal * 2 - 1))
                val index = row * SAMPLE_WIDTH + column
                // The sample is quantised to 8 bits, as iOS draws it into an 8-bit context.
                red[index] = BleedRgb.linear(quantized(grid[index * 3]))
                green[index] = BleedRgb.linear(quantized(grid[index * 3 + 1]))
                blue[index] = BleedRgb.linear(quantized(grid[index * 3 + 2]))
                weights[index] = rowWeight * columnWeight
            }
        }
        return dominantCluster(red, green, blue, weights) ?: weightedAverage(red, green, blue, weights)
    }

    private fun quantized(value: Double): Double = value.roundToInt().coerceIn(0, 255) / 255.0

    private fun weightedAverage(red: DoubleArray, green: DoubleArray, blue: DoubleArray, weights: DoubleArray): BleedRgb {
        var r = 0.0
        var g = 0.0
        var b = 0.0
        var total = 0.0
        for (index in weights.indices) {
            r += red[index] * weights[index]
            g += green[index] * weights[index]
            b += blue[index] * weights[index]
            total += weights[index]
        }
        if (total <= 0) return BleedRgb(0.5, 0.5, 0.5)
        return BleedRgb(BleedRgb.encoded(r / total), BleedRgb.encoded(g / total), BleedRgb.encoded(b / total))
    }

    private fun dominantCluster(
        red: DoubleArray,
        green: DoubleArray,
        blue: DoubleArray,
        weights: DoubleArray,
        k: Int = 3,
        iterations: Int = 10,
    ): BleedRgb? {
        val points = Array(weights.size) { OkLab.fromLinear(red[it], green[it], blue[it]) }
        if (points.size < k) return null

        // Deterministic seeds: lightness quantiles (dark, mid, light).
        val byLightness = points.indices.sortedBy { points[it].l }
        val centers = Array(k) { index -> points[byLightness[(byLightness.size - 1) * (2 * index + 1) / (2 * k)]] }
        val assignment = IntArray(points.size)

        repeat(iterations) {
            for ((index, point) in points.withIndex()) {
                var best = 0
                var bestDistance = Double.POSITIVE_INFINITY
                for ((centerIndex, center) in centers.withIndex()) {
                    val dl = point.l - center.l
                    val da = point.a - center.a
                    val db = point.b - center.b
                    val distance = dl * dl + da * da + db * db
                    if (distance < bestDistance) {
                        bestDistance = distance
                        best = centerIndex
                    }
                }
                assignment[index] = best
            }
            val sums = Array(k) { DoubleArray(4) }
            for ((index, point) in points.withIndex()) {
                val sum = sums[assignment[index]]
                val weight = weights[index]
                sum[0] += point.l * weight
                sum[1] += point.a * weight
                sum[2] += point.b * weight
                sum[3] += weight
            }
            for (cluster in 0 until k) {
                val sum = sums[cluster]
                if (sum[3] > 0) centers[cluster] = OkLab(sum[0] / sum[3], sum[1] / sum[3], sum[2] / sum[3])
            }
        }

        val clusterWeights = DoubleArray(k)
        for ((index, cluster) in assignment.withIndex()) clusterWeights[cluster] += weights[index]
        // Dominance, nudged toward colourful clusters and away from crushed shadows and blown highlights.
        var winner = -1
        var bestScore = Double.NEGATIVE_INFINITY
        for (cluster in 0 until k) {
            val center = centers[cluster]
            var score = clusterWeights[cluster] * (1 + 2.5 * center.chroma)
            if (center.l < 0.18 || center.l > 0.95) score *= 0.6
            // Swift's max(by:) keeps the first of equal scores.
            if (score > bestScore) {
                bestScore = score
                winner = cluster
            }
        }
        return if (winner >= 0) centers[winner].gamutMapped() else null
    }

    // endregion
}

/** The image as a bitmap whose pixels can be read: a software copy of an Android hardware bitmap. */
internal expect fun ImageBitmap.readable(): ImageBitmap
