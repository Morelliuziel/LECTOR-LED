package com.laserfachadas.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import com.laserfachadas.core.Marker
import kotlin.math.max

/** One rendering path for live overlay, saved-image interactive view, JPEG and PDF. */
object MarkerRenderer {
    fun draw(canvas: Canvas, points: List<Marker>, width: Float, height: Float, selected: Int = -1) {
        val minDim = minOf(width, height)
        val radius = max(10f, minDim * 0.019f)
        val textSize = max(13f, minDim * 0.026f)
        drawAt(canvas, points.map { Pair(it.x * width, it.y * height) }, radius, textSize, selected)
    }

    /** Coordinates are already in the Canvas coordinate system. */
    fun drawAt(canvas: Canvas, centers: List<Pair<Float, Float>>,
               radius: Float, textSize: Float, selected: Int = -1) {
        val stroke = max(2f, radius * 0.22f)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
        centers.forEachIndexed { index, center ->
            val x = center.first
            val y = center.second
            if (selected == index) {
                p.style = Paint.Style.STROKE
                p.strokeWidth = stroke + 4f
                p.color = Color.YELLOW
                canvas.drawCircle(x, y, radius + stroke + 4f, p)
            }
            p.style = Paint.Style.STROKE
            p.strokeWidth = stroke + 2f
            p.color = Color.BLACK
            canvas.drawCircle(x, y, radius, p)
            p.color = Color.RED
            p.strokeWidth = stroke
            canvas.drawCircle(x, y, radius, p)
            p.style = Paint.Style.FILL
            p.color = Color.WHITE
            canvas.drawCircle(x, y, radius * 0.65f, p)
            p.color = Color.RED
            canvas.drawCircle(x, y, radius * 0.31f, p)
            p.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            p.textAlign = Paint.Align.CENTER
            p.textSize = textSize
            p.style = Paint.Style.STROKE
            p.strokeWidth = max(3f, textSize * 0.23f)
            p.color = Color.BLACK
            val ty = y + radius + textSize + 3f
            canvas.drawText("${index + 1}", x, ty, p)
            p.style = Paint.Style.FILL
            p.color = Color.WHITE
            canvas.drawText("${index + 1}", x, ty, p)
        }
    }

    fun markedBitmap(source: Bitmap, points: List<Marker>): Bitmap {
        val result = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        canvas.drawBitmap(source, 0f, 0f, null)
        draw(canvas, points, source.width.toFloat(), source.height.toFloat())
        return result
    }
}
