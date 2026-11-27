package com.laserfachadas.vision

import android.graphics.Rect
import androidx.camera.core.ImageProxy
import com.laserfachadas.core.Marker
import kotlin.math.max
import kotlin.math.min

/**
 * A real-time, single-stroke YUV laser spot detector.
 * CameraX must supply YUV_420_888. Uses a 2-pixel sampling grid; no JPEG encode,
 * ML model, GPU, or camera preview copies are needed during analysis.
 * A point is generated only on the rising edge of a compact, chromatically
 * laser-like bright component; the component's movement does not create a trail.
 */
class LaserDetector {
    data class Result(val point: Marker, val timeNs: Long)
    private var gridW = 0
    private var gridH = 0
    private var baseline = IntArray(0)
    private var mask = ByteArray(0)
    private var strength = ByteArray(0)
    private var queue = IntArray(0)
    private var frameCount = 0
    private var laserActive = false
    private var missingFrames = 0
    private var lastEventNs = 0L

    fun reset() {
        gridW = 0; gridH = 0
        baseline = IntArray(0); mask = ByteArray(0); strength = ByteArray(0); queue = IntArray(0)
        frameCount = 0; laserActive = false; missingFrames = 0; lastEventNs = 0L
    }

    fun analyze(image: ImageProxy): Result? {
        if (image.planes.size < 3) return null
        val crop = image.cropRect
        val w = max(1, (crop.width() + 1) / 2)
        val h = max(1, (crop.height() + 1) / 2)
        if (w != gridW || h != gridH) {
            reset()
            gridW = w; gridH = h
            baseline = IntArray(w * h)
            mask = ByteArray(w * h)
            strength = ByteArray(w * h)
            queue = IntArray(w * h)
        }
        val yPlane = image.planes[0]
        val uPlane = image.planes[1]
        val vPlane = image.planes[2]
        val yBuf = yPlane.buffer
        val uBuf = uPlane.buffer
        val vBuf = vPlane.buffer
        val warm = frameCount < 7
        var found = 0

        for (gy in 0 until h) {
            val py = min(crop.bottom - 1, crop.top + 2 * gy)
            val yRow = py * yPlane.rowStride
            val uvY = py / 2
            val uRow = uvY * uPlane.rowStride
            val vRow = uvY * vPlane.rowStride
            for (gx in 0 until w) {
                val px = min(crop.right - 1, crop.left + 2 * gx)
                val idx = gy * w + gx
                val lum = yBuf.get(yRow + px * yPlane.pixelStride).toInt() and 0xff
                val u = uBuf.get(uRow + (px / 2) * uPlane.pixelStride).toInt() and 0xff
                val v = vBuf.get(vRow + (px / 2) * vPlane.pixelStride).toInt() and 0xff

                if (warm) {
                    baseline[idx] = lum
                    mask[idx] = 0
                    continue
                }
                val change = lum - baseline[idx]
                // Red laser: high Cr; green laser: low Cb and Cr. Both must be
                // brighter than their local temporal baseline, not merely bright.
                val red = v >= 155 && v - u >= 35 && lum >= 70
                val green = u <= 111 && v <= 119 && lum >= 105
                // Very bright spots may lose all color because the sensor clips to white.
                val saturatedCore = lum >= 245 && change >= 95
                val spot = (change >= 22 && (red || green)) || saturatedCore
                if (spot) {
                    mask[idx] = 1
                    strength[idx] = change.coerceIn(0, 255).toByte()
                    found++
                    // Do not learn the active laser spot into the background.
                } else {
                    mask[idx] = 0
                    // 1/16 EMA rejects gradual ambient lighting changes.
                    baseline[idx] += (lum - baseline[idx]) / 16
                }
            }
        }
        frameCount++
        if (warm) return null
        val coarse = if (found > 0) bestComponent(crop) else null
        val candidate = coarse?.let { refineSpot(image, crop, it.first, it.second) }
        val time = image.imageInfo.timestamp
        if (candidate == null) {
            missingFrames++
            if (missingFrames >= 2) laserActive = false
            return null
        }
        missingFrames = 0
        if (laserActive) return null // Same continuous stroke, never leave a trail.
        laserActive = true
        if (lastEventNs != 0L && time - lastEventNs < 120_000_000L) return null
        lastEventNs = time
        return Result(candidate, time)
    }

    private fun bestComponent(crop: Rect): Pair<Float, Float>? {
        val w = gridW
        val h = gridH
        var bestScore = Double.NEGATIVE_INFINITY
        var bestX = -1.0
        var bestY = -1.0

        for (i in mask.indices) {
            if (mask[i].toInt() != 1) continue
            var head = 0
            var tail = 1
            queue[0] = i
            mask[i] = 2
            var count = 0
            var strongestChange = 0
            var totalX = 0.0
            var totalY = 0.0
            var minX = w
            var maxX = 0
            var minY = h
            var maxY = 0

            while (head < tail) {
                val at = queue[head++]
                val cx = at % w
                val cy = at / w
                count++
                strongestChange = max(strongestChange, strength[at].toInt() and 0xff)
                totalX += cx
                totalY += cy
                minX = min(minX, cx); maxX = max(maxX, cx)
                minY = min(minY, cy); maxY = max(maxY, cy)
                for (dy in -1..1) {
                    val ny = cy + dy
                    if (ny !in 0 until h) continue
                    for (dx in -1..1) {
                        val nx = cx + dx
                        if ((dx == 0 && dy == 0) || nx !in 0 until w) continue
                        val next = ny * w + nx
                        if (mask[next].toInt() == 1) {
                            mask[next] = 2
                            queue[tail++] = next
                        }
                    }
                }
            }
            val bw = maxX - minX + 1
            val bh = maxY - minY + 1
            // Reject isolated sensor noise, long reflections, floodlit regions.
            if ((count < 2 && strongestChange < 75) || count > 190 || bw > 24 || bh > 24) continue
            val aspect = max(bw.toDouble() / bh, bh.toDouble() / bw)
            if (aspect > 3.0) continue
            val compactness = count.toDouble() / (bw * bh)
            if (compactness < 0.15) continue
            val score = count * compactness / aspect
            if (score > bestScore) {
                bestScore = score
                // center of the sampled 2x2 sensor cell, normalized to ViewPort crop
                bestX = ((totalX / count) * 2.0 + 1.0) / crop.width()
                bestY = ((totalY / count) * 2.0 + 1.0) / crop.height()
            }
        }
        if (bestX < 0.0) return null
        return Pair(bestX.toFloat(), bestY.toFloat())
    }

    /** Full-resolution, brightness-weighted centroid refinement around the coarse blob. */
    private fun refineSpot(image: ImageProxy, crop: Rect, u: Float, v: Float): Marker {
        val yy = image.planes[0]
        val uu = image.planes[1]
        val vv = image.planes[2]
        val centerX = crop.left + u * crop.width()
        val centerY = crop.top + v * crop.height()
        var total = 0.0
        var sumX = 0.0
        var sumY = 0.0
        val fromY = max(crop.top, centerY.toInt() - 8)
        val toY = min(crop.bottom - 1, centerY.toInt() + 8)
        val fromX = max(crop.left, centerX.toInt() - 8)
        val toX = min(crop.right - 1, centerX.toInt() + 8)
        for (y in fromY..toY) {
            val rowY = y * yy.rowStride
            val rowU = (y / 2) * uu.rowStride
            val rowV = (y / 2) * vv.rowStride
            for (x in fromX..toX) {
                val lum = yy.buffer.get(rowY + x * yy.pixelStride).toInt() and 0xff
                val chromaU = uu.buffer.get(rowU + (x / 2) * uu.pixelStride).toInt() and 0xff
                val chromaV = vv.buffer.get(rowV + (x / 2) * vv.pixelStride).toInt() and 0xff
                val gx = ((x - crop.left) / 2).coerceIn(0, gridW - 1)
                val gy = ((y - crop.top) / 2).coerceIn(0, gridH - 1)
                val delta = lum - baseline[gy * gridW + gx]
                val red = chromaV >= 155 && chromaV - chromaU >= 35 && lum >= 70
                val green = chromaU <= 111 && chromaV <= 119 && lum >= 105
                if (delta >= 20 && (red || green || (lum >= 245 && delta >= 95))) {
                    val weight = delta.toDouble() * delta
                    total += weight
                    sumX += (x + 0.5) * weight
                    sumY += (y + 0.5) * weight
                }
            }
        }
        val refinedU = if (total > 0.0) ((sumX / total) - crop.left) / crop.width() else u.toDouble()
        val refinedV = if (total > 0.0) ((sumY / total) - crop.top) / crop.height() else v.toDouble()
        return rotateNormalized(refinedU.toFloat(), refinedV.toFloat(), image.imageInfo.rotationDegrees)
    }

    companion object {
        /** Coordinates in the CameraX common ViewPort, always portrait/upright. */
        fun rotateNormalized(x: Float, y: Float, degrees: Int): Marker {
            val (nx, ny) = when (degrees) {
                90 -> Pair(1f - y, x)
                180 -> Pair(1f - x, 1f - y)
                270 -> Pair(y, 1f - x)
                else -> Pair(x, y)
            }
            return Marker(nx.coerceIn(0f, 1f), ny.coerceIn(0f, 1f))
        }
    }
}
