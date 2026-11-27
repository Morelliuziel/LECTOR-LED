package com.laserfachadas.ui

import android.content.Context
import android.graphics.Canvas
import android.view.View
import com.laserfachadas.core.Marker

class MarkerOverlayView(context: Context) : View(context) {
    var points: List<Marker> = emptyList()
        set(value) { field = value.toList(); invalidate() }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val density = resources.displayMetrics.density
        MarkerRenderer.drawAt(canvas, points.map { Pair(it.x * width, it.y * height) },
            16f * density, 15f * density)
    }
}
