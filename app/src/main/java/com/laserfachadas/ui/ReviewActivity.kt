package com.laserfachadas.ui

import android.graphics.Bitmap
import android.os.Bundle
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import androidx.activity.ComponentActivity
import com.laserfachadas.core.InspectionPoint
import com.laserfachadas.core.Marker
import com.laserfachadas.data.ProjectRepository
import java.io.File

/** Required 50/50 split: annotated image on top, mandatory form on bottom. */
class ReviewActivity : ComponentActivity() {
    private lateinit var bitmap: Bitmap
    private lateinit var photoFile: File
    private lateinit var nameField: EditText
    private lateinit var saveButton: android.widget.Button
    private var points = mutableListOf<InspectionPoint>()
    private data class Entry(val problem: EditText, val place: EditText, val description: EditText)
    private val entries = mutableListOf<Entry>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val path = intent.getStringExtra("photo") ?: run { finish(); return }
        photoFile = File(path)
        if (!photoFile.exists() || photoFile.parentFile?.canonicalFile != cacheDir.canonicalFile) {
            Ui.toast(this, "Captura temporal no encontrada")
            finish()
            return
        }
        try {
            bitmap = ProjectRepository.decodeCapturedPhoto(photoFile)
        } catch (err: Exception) {
            Ui.toast(this, "Foto ilegible: ${err.message}")
            finish()
            return
        }
        val coords = intent.getFloatArrayExtra("points") ?: FloatArray(0)
        for (i in 0 until coords.size / 2) {
            points.add(InspectionPoint(i + 1, Marker(coords[i * 2], coords[i * 2 + 1])))
        }
        render()
    }

    private fun render() {
        val root = Ui.column(this)
        root.addView(Ui.header(this, "Revisar y guardar"))
        val top = ImageBoardView(this).apply {
            image = bitmap
            points = this@ReviewActivity.points.map { it.marker }
            contentDescription = "Fotografía con ${points.size} marcadores numerados"
        }
        root.addView(top, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        val form = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16f), dp(14f), dp(16f), dp(25f))
        }
        form.addView(Ui.heading(this, "Ficha de inspección", 22f))
        form.addView(Ui.subtitle(this, "Todos los campos son obligatorios. Cada ficha corresponde al número de la fotografía."))
        nameField = Ui.field(this, "Nombre general de la captura *").apply {
            filters = arrayOf(android.text.InputFilter.LengthFilter(100))
        }
        form.addView(nameField, Ui.pad(this, 8))
        points.forEach { point ->
            val title = Ui.heading(this, "Punto ${point.number}", 18f)
            form.addView(title, Ui.pad(this, 20))
            val problem = Ui.field(this, "Problema *")
            val place = Ui.field(this, "Lugar *")
            val description = Ui.field(this, "Breve descripción *", multiline = true)
            form.addView(problem, Ui.pad(this, 5))
            form.addView(place, Ui.pad(this, 8))
            form.addView(description, Ui.pad(this, 8))
            entries.add(Entry(problem, place, description))
        }
        saveButton = Ui.button(this, "Guardar captura y fichas") { saveProject() }
        form.addView(saveButton, Ui.pad(this, 22))
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            addView(form)
        }
        root.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        setContentView(root)
    }

    private fun saveProject() {
        var firstInvalid: EditText? = null
        fun requireField(field: EditText): String {
            val text = field.text.toString().trim()
            if (text.isEmpty()) {
                field.error = "Campo obligatorio"
                if (firstInvalid == null) firstInvalid = field
            }
            return text
        }
        val name = requireField(nameField)
        points.forEachIndexed { i, point ->
            val entry = entries[i]
            point.problem = requireField(entry.problem)
            point.place = requireField(entry.place)
            point.description = requireField(entry.description)
        }
        if (firstInvalid != null) {
            firstInvalid?.requestFocus()
            Ui.toast(this, "Completá el nombre, Problema, Lugar y Descripción de cada punto")
            return
        }
        saveButton.isEnabled = false
        val appCtx = applicationContext
        Thread {
            val outcome = runCatching { ProjectRepository(appCtx).create(name, points, bitmap) }
            runOnUiThread {
                outcome.onSuccess {
                    photoFile.delete()
                    Ui.toast(this, "Captura guardada: ${it.name}")
                    finish()
                }.onFailure {
                    saveButton.isEnabled = true
                    Ui.toast(this, "No se pudo guardar: ${it.localizedMessage}")
                }
            }
        }.start()
    }

    private fun dp(value: Float): Int = (value * resources.displayMetrics.density + 0.5f).toInt()
}