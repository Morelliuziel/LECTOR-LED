package com.laserfachadas.ui

import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.ComponentActivity
import com.laserfachadas.data.ProjectRepository
import java.text.DateFormat
import java.util.Date

class GalleryActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); render() }
    override fun onResume() { super.onResume(); render() }

    private fun render() {
        val repo = ProjectRepository(this)
        val outer = Ui.column(this)
        outer.addView(Ui.header(this, "Imágenes guardadas"))
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16f), 0, dp(16f), dp(16f))
        }
        val projects = repo.all()
        if (projects.isEmpty()) {
            content.addView(Ui.subtitle(this, "Todavía no hay capturas. Hacé una inspección y completá su ficha para guardarla."))
        }
        projects.forEach { project ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = Ui.shape(Ui.CARD, Ui.OUTLINE)
                setPadding(dp(10f), dp(10f), dp(12f), dp(10f))
            }
            val bmp = runCatching { repo.thumbnail(project) }.getOrNull()
            if (bmp != null) {
                val thumb = ImageView(this).apply {
                    setImageBitmap(bmp)
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    contentDescription = "Fotografía de ${project.name}"
                }
                card.addView(thumb, LinearLayout.LayoutParams(dp(92f), dp(84f)))
            }
            val text = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(13f), 0, 0, 0)
            }
            text.addView(Ui.heading(this, project.name, 17f))
            text.addView(Ui.subtitle(this, "${project.points.size} puntos · ${DateFormat.getDateInstance().format(Date(project.createdAt))}"))
            card.addView(text, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            card.setOnClickListener {
                startActivity(Intent(this, DetailActivity::class.java).putExtra("id", project.id))
            }
            content.addView(card, Ui.pad(this, 12))
        }
        outer.addView(ScrollView(this).apply { addView(content) })
        setContentView(outer)
    }

    private fun dp(v: Float): Int = (v * resources.displayMetrics.density + 0.5f).toInt()
}
