package com.laserfachadas.export

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Environment
import android.provider.MediaStore
import com.laserfachadas.core.InspectionPoint
import com.laserfachadas.core.InspectionProject
import com.laserfachadas.ui.MarkerRenderer
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.min

object ProjectExporter {
    private fun fileName(name: String): String = name.trim()
        .replace(Regex("[^\\p{L}\\p{N}._ -]"), "_")
        .take(75).ifBlank { "Inspeccion" }

    fun saveMarkedImage(context: Context, project: InspectionProject, image: Bitmap): String {
        val marked = MarkerRenderer.markedBitmap(image, project.points.map { it.marker })
        try {
            val name = "${fileName(project.name)}_${stamp()}.jpg"
            return writeMedia(context, name, "image/jpeg", Environment.DIRECTORY_PICTURES,
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI) { output ->
                check(marked.compress(Bitmap.CompressFormat.JPEG, 95, output)) { "No se pudo codificar imagen" }
            }
        } finally {
            marked.recycle()
        }
    }

    fun savePdf(context: Context, project: InspectionProject, image: Bitmap): String {
        val name = "${fileName(project.name)}_${stamp()}.pdf"
        val pdf = PdfDocument()
        try {
            PdfLayout(pdf, project, image).render()
            return writeMedia(context, name, "application/pdf", Environment.DIRECTORY_DOWNLOADS,
                MediaStore.Downloads.EXTERNAL_CONTENT_URI) { output -> pdf.writeTo(output) }
        } finally {
            pdf.close()
        }
    }

    private fun stamp(): String = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())

    private fun writeMedia(context: Context, display: String, mime: String, directory: String,
                           collection: android.net.Uri, writer: (OutputStream) -> Unit): String {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, display)
            put(MediaStore.MediaColumns.MIME_TYPE, mime)
            put(MediaStore.MediaColumns.RELATIVE_PATH, "$directory/LaserFachadas")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = resolver.insert(collection, values)
            ?: throw IllegalStateException("Android rechazó la creación del archivo")
        try {
            resolver.openOutputStream(uri, "w")?.use { writer(it) }
                ?: throw IllegalStateException("No se pudo abrir el archivo para escritura")
            val ready = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
            check(resolver.update(uri, ready, null, null) > 0) { "No se pudo publicar el archivo" }
            return "$directory/LaserFachadas/$display"
        } catch (error: Exception) {
            resolver.delete(uri, null, null)
            throw error
        }
    }

    /** A4 portrait PDF: heading, image in upper half, divider, numbered data below. */
    private class PdfLayout(
        private val pdf: PdfDocument,
        private val project: InspectionProject,
        private val image: Bitmap
    ) {
        private val width = 595f
        private val height = 842f
        private val left = 43f
        private val right = 552f
        private val bottom = 805f
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        private lateinit var page: PdfDocument.Page
        private lateinit var canvas: Canvas
        private var pageNumber = 0
        private var y = 0f

        fun render() {
            nextPage(first = true)
            if (project.points.isEmpty()) {
                writeWrapped("Sin puntos registrados.", 12f, false, Color.DKGRAY, 16f)
            }
            project.points.forEach { drawEntry(it) }
            finishPage()
        }

        private fun nextPage(first: Boolean) {
            if (pageNumber > 0) finishPage()
            pageNumber++
            page = pdf.startPage(PdfDocument.PageInfo.Builder(width.toInt(), height.toInt(), pageNumber).create())
            canvas = page.canvas
            canvas.drawColor(Color.WHITE)
            p.textAlign = Paint.Align.LEFT
            p.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            p.textSize = 17f
            p.color = Color.rgb(26, 37, 55)
            val title = project.name
            // Keep even long user titles readable without clipping the image region.
            val titleSize = when {
                title.length > 110 -> 11f
                title.length > 70 -> 13f
                else -> 17f
            }
            p.textSize = titleSize
            var headerY = 36f
            wrap(title, p, right - left).take(5).forEach { line ->
                canvas.drawText(line, left, headerY, p)
                headerY += titleSize + 3f
            }
            p.textSize = 10f
            p.typeface = Typeface.DEFAULT
            p.color = Color.DKGRAY
            canvas.drawText("Inspección de fachada  ·  ${project.points.size} puntos", left, headerY + 5f, p)
            if (first) {
                val source = RectF(0f, 0f, image.width.toFloat(), image.height.toFloat())
                val area = RectF(left, maxOf(95f, headerY + 17f), right, 411f)
                val scale = min(area.width() / source.width(), area.height() / source.height())
                val drawnW = image.width * scale
                val drawnH = image.height * scale
                val rect = RectF(
                    area.centerX() - drawnW / 2f, area.centerY() - drawnH / 2f,
                    area.centerX() + drawnW / 2f, area.centerY() + drawnH / 2f
                )
                p.isFilterBitmap = true
                canvas.drawBitmap(image, null, rect, p)
                MarkerRenderer.drawAt(canvas, project.points.map { pt ->
                    Pair(rect.left + pt.marker.x * rect.width(), rect.top + pt.marker.y * rect.height())
                }, 9f, 11f)
                divider(429f)
                y = 451f
            } else {
                divider(maxOf(88f, headerY + 16f))
                y = maxOf(110f, headerY + 39f)
            }
        }

        private fun finishPage() {
            p.style = Paint.Style.FILL
            p.color = Color.GRAY
            p.typeface = Typeface.DEFAULT
            p.textSize = 9f
            canvas.drawText("Láser Fachadas", left, 828f, p)
            p.textAlign = Paint.Align.RIGHT
            canvas.drawText("Página $pageNumber", right, 828f, p)
            p.textAlign = Paint.Align.LEFT
            pdf.finishPage(page)
        }

        private fun divider(at: Float) {
            p.color = Color.rgb(214, 220, 230)
            p.strokeWidth = 1.2f
            canvas.drawLine(left, at, right, at, p)
        }

        private fun drawEntry(entry: InspectionPoint) {
            val problemLine = "${entry.number}: ${entry.problem}"
            val placeLine = entry.place
            val descLine = entry.description
            val estimate = estimated(problemLine, 13f, 17f) +
                estimated(placeLine, 11f, 15f) + estimated(descLine, 11f, 15f) + 17f
            if (y + estimate > bottom && estimate < 650f) nextPage(first = false)
            writeWrapped(problemLine, 13f, true, Color.rgb(28, 40, 58), 17f)
            writeWrapped(placeLine, 11f, false, Color.rgb(74, 87, 104), 15f)
            writeWrapped(descLine, 11f, false, Color.rgb(45, 56, 69), 15f)
            y += 10f
            if (y < bottom - 12f) divider(y)
            y += 8f
        }

        private fun estimated(text: String, size: Float, lineHeight: Float): Float {
            p.textSize = size
            p.typeface = Typeface.DEFAULT
            return wrap(text, p, right - left).size * lineHeight
        }

        private fun writeWrapped(text: String, size: Float, bold: Boolean, color: Int, lineHeight: Float) {
            p.typeface = if (bold) Typeface.create(Typeface.DEFAULT, Typeface.BOLD) else Typeface.DEFAULT
            p.textSize = size
            p.color = color
            p.style = Paint.Style.FILL
            val lines = wrap(text, p, right - left)
            lines.forEach { line ->
                if (y + lineHeight > bottom) {
                    nextPage(first = false)
                    p.typeface = if (bold) Typeface.create(Typeface.DEFAULT, Typeface.BOLD) else Typeface.DEFAULT
                    p.textSize = size
                    p.color = color
                }
                canvas.drawText(line, left, y, p)
                y += lineHeight
            }
        }

        private fun wrap(text: String, paint: Paint, maxWidth: Float): List<String> {
            if (text.isBlank()) return listOf(" ")
            val result = mutableListOf<String>()
            text.replace("\r", "").split('\n').forEach { paragraph ->
                if (paragraph.isBlank()) { result.add(" "); return@forEach }
                var current = ""
                paragraph.split(Regex("\\s+")).forEach { word ->
                    var rest = word
                    // A single unspaced word can exceed the page width.
                    while (rest.isNotEmpty()) {
                        val proposed = if (current.isEmpty()) rest else "$current $rest"
                        if (paint.measureText(proposed) <= maxWidth) { current = proposed; rest = "" }
                        else if (current.isNotEmpty()) { result.add(current); current = "" }
                        else {
                            val fit = paint.breakText(rest, true, maxWidth, null).coerceAtLeast(1)
                            result.add(rest.substring(0, fit))
                            rest = rest.substring(fit)
                        }
                    }
                }
                if (current.isNotEmpty()) result.add(current)
            }
            return result
        }
    }
}