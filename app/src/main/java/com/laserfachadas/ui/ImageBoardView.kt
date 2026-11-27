package com.laserfachadas.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import com.laserfachadas.core.Marker
import kotlin.math.hypot
import kotlin.math.min

/** Fit-center bitmap with editable marker hit-testing, pinch zoom and dragging. */
class ImageBoardView(context: Context) : View(context) {
    var image: Bitmap? = null
        set(value) { field = value; resetTransform() }
    var points: List<Marker> = emptyList()
        set(value) { field = value.toList(); invalidate() }
    var selected = -1
        set(value) { field = value; invalidate() }
    var onMarkerTap: ((Int) -> Unit)? = null
    private val matrix = Matrix()
    private val inverse = Matrix()
    private var userScale = 1f
    private var lastX = 0f
    private var lastY = 0f
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val zoom = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(detector: ScaleGestureDetector): Boolean {
            val factor = detector.scaleFactor.coerceIn(0.8f, 1.25f)
            val desired = (userScale * factor).coerceIn(1f, 6f)
            matrix.postScale(desired / userScale, desired / userScale, detector.focusX, detector.focusY)
            userScale = desired
            invalidate()
            return true
        }
    })
    private val gestures = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDown(e: MotionEvent): Boolean = true
        override fun onSingleTapUp(e: MotionEvent): Boolean {
            val src = image ?: return false
            val location = floatArrayOf(e.x, e.y)
            if (!matrix.invert(inverse)) return false
            inverse.mapPoints(location)
            val mx = location[0] / src.width
            val my = location[1] / src.height
            val values = FloatArray(9)
            matrix.getValues(values)
            val hitRadius = context.resources.displayMetrics.density * 42f / (src.width * values[Matrix.MSCALE_X])
            val hitY = context.resources.displayMetrics.density * 42f / (src.height * values[Matrix.MSCALE_Y])
            val index = points.indices.minByOrNull { i ->
                val pt = points[i]
                val dx = (pt.x - mx) / hitRadius
                val dy = (pt.y - my) / hitY
                dx * dx + dy * dy
            } ?: return false
            val pt = points[index]
            val dx = (pt.x - mx) / hitRadius
            val dy = (pt.y - my) / hitY
            if (dx * dx + dy * dy <= 1f) {
                selected = index
                onMarkerTap?.invoke(index)
                return true
            }
            return false
        }
        override fun onDoubleTap(e: MotionEvent): Boolean { resetTransform(); return true }
    })

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        resetTransform()
    }

    private fun resetTransform() {
        matrix.reset()
        userScale = 1f
        val bmp = image
        if (bmp != null && width > 0 && height > 0) {
            val scale = min(width.toFloat() / bmp.width, height.toFloat() / bmp.height)
            val dx = (width - bmp.width * scale) / 2f
            val dy = (height - bmp.height * scale) / 2f
            matrix.setScale(scale, scale)
            matrix.postTranslate(dx, dy)
        }
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(Ui.BG)
        val bmp = image ?: return
        canvas.save()
        canvas.concat(matrix)
        canvas.drawBitmap(bmp, 0f, 0f, paint)
        canvas.restore()
        val mapped = points.map { pt ->
            val xy = floatArrayOf(pt.x * bmp.width, pt.y * bmp.height)
            matrix.mapPoints(xy)
            Pair(xy[0], xy[1])
        }
        val density = resources.displayMetrics.density
        MarkerRenderer.drawAt(canvas, mapped, 16f * density, 15f * density, selected)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        zoom.onTouchEvent(event)
        gestures.onTouchEvent(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> { lastX = event.x; lastY = event.y }
            MotionEvent.ACTION_MOVE -> {
                if (!zoom.isInProgress && event.pointerCount == 1 && userScale > 1f) {
                    matrix.postTranslate(event.x - lastX, event.y - lastY)
                    invalidate()
                }
                lastX = event.x; lastY = event.y
            }
            MotionEvent.ACTION_UP -> performClick()
        }
        return true
    }
    override fun performClick(): Boolean { super.performClick(); return true }
}
