package com.laserfachadas.ui

import android.graphics.Bitmap
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.ComponentActivity
import com.laserfachadas.core.InspectionProject
import com.laserfachadas.data.ProjectRepository
import com.laserfachadas.export.ProjectExporter

/** Interactive saved-image board: tap numbered targets; change + persist all field values. */
class DetailActivity : ComponentActivity() {
    private lateinit var repo: ProjectRepository
    private lateinit var project: InspectionProject
    private lateinit var photo: Bitmap
    private lateinit var board: ImageBoardView
    private lateinit var title: TextView
    private lateinit var problem: EditText
    private lateinit var place: EditText
    private lateinit var description: EditText
    private lateinit var save: Button
    private lateinit var imageExport: Button
    private lateinit var pdfExport: Button
    private var selected = -1
    private var busy = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        repo = ProjectRepository(applicationContext)
        try {
            project = repo.find(intent.getStringExtra("id") ?: error("Falta identificador"))
            photo = repo.image(project)
        } catch (error: Exception) {
            Ui.toast(this, "No se pudo abrir el proyecto: ${error.localizedMessage}")
            finish()
            return
        }
        render()
    }

    private fun render() {
        val root = Ui.column(this)
        root.addView(Ui.header(this, project.name))
        board = ImageBoardView(this).apply {
            image = photo
            points = project.points.map { it.marker }
            onMarkerTap = { select(it) }
            contentDescription = "Imagen ampliable. Tocá un número para editar su ficha."
        }
        root.addView(board, LinearLayout.LayoutParams(-1, 0, 1.25f))

        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(15f), dp(8f), dp(15f), dp(22f))
        }
        title = Ui.heading(this, "Seleccioná un punto", 19f)
        panel.addView(title)
        panel.addView(Ui.subtitle(this, "Tocá una diana para consultar/editar. Pellizcá para ampliar; doble toque para restablecer."))
        problem = Ui.field(this, "Problema *")
        place = Ui.field(this, "Lugar *")
        description = Ui.field(this, "Breve descripción *", multiline = true)
        panel.addView(problem, Ui.pad(this, 5))
        panel.addView(place, Ui.pad(this, 8))
        panel.addView(description, Ui.pad(this, 8))
        save = Ui.button(this, "Guardar cambios") { execute(null) }
        imageExport = Ui.button(this, "Descargar imagen marcada") { execute("image") }
        pdfExport = Ui.button(this, "Exportar PDF") { execute("pdf") }
        panel.addView(save, Ui.pad(this, 15))
        panel.addView(imageExport, Ui.pad(this, 8))
        panel.addView(pdfExport, Ui.pad(this, 8))
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            addView(panel)
        }
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
        if (project.points.isNotEmpty()) select(0)
        else setInputsEnabled(false)
    }

    private fun select(index: Int) {
        if (busy || index !in project.points.indices) return
        syncCurrent()
        selected = index
        val point = project.points[index]
        board.selected = index
        title.text = "Punto ${point.number} · ${point.problem}"
        problem.setText(point.problem)
        place.setText(point.place)
        description.setText(point.description)
        setInputsEnabled(true)
    }

    private fun syncCurrent() {
        if (selected !in project.points.indices) return
        project.points[selected].apply {
            problem = this@DetailActivity.problem.text.toString().trim()
            place = this@DetailActivity.place.text.toString().trim()
            description = this@DetailActivity.description.text.toString().trim()
        }
    }

    private fun setInputsEnabled(enabled: Boolean) {
        problem.isEnabled = enabled
        place.isEnabled = enabled
        description.isEnabled = enabled
    }

    private fun execute(export: String?) {
        if (busy) return
        syncCurrent()
        val incomplete = project.points.indexOfFirst { !it.valid() }
        if (incomplete >= 0) {
            select(incomplete)
            Ui.toast(this, "Completá Problema, Lugar y Descripción en el punto ${incomplete + 1}")
            return
        }
        busy = true
        save.isEnabled = false
        imageExport.isEnabled = false
        pdfExport.isEnabled = false
        setInputsEnabled(false)
        val appCtx = applicationContext
        Thread {
            val result = runCatching {
                repo.update(project)
                when (export) {
                    "image" -> ProjectExporter.saveMarkedImage(appCtx, project, photo)
                    "pdf" -> ProjectExporter.savePdf(appCtx, project, photo)
                    else -> "Cambios guardados"
                }
            }
            runOnUiThread {
                busy = false
                save.isEnabled = true
                imageExport.isEnabled = true
                pdfExport.isEnabled = true
                setInputsEnabled(selected >= 0)
                result.onSuccess { path -> Ui.toast(this, if (export == null) path else "Archivo guardado en $path") }
                    .onFailure { Ui.toast(this, "Error: ${it.localizedMessage}") }
                if (selected in project.points.indices) {
                    title.text = "Punto ${selected + 1} · ${project.points[selected].problem}"
                }
            }
        }.start()
    }

    private fun dp(value: Float): Int = (value * resources.displayMetrics.density + 0.5f).toInt()
}