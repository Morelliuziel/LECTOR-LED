package com.laserfachadas.ui

import android.content.Intent
import android.os.Bundle
import android.widget.LinearLayout
import android.widget.ScrollView
import androidx.activity.ComponentActivity

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val container = Ui.column(this)
        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22f), dp(25f), dp(22f), dp(22f))
        }
        body.addView(Ui.heading(this, "Láser Fachadas", 30f))
        body.addView(Ui.subtitle(this, "Inspecciones visuales de fachadas, con puntos numerados y fichas editables."))
        body.addView(Ui.heading(this, "CAPTURA", 16f), Ui.pad(this, 28))
        body.addView(Ui.button(this, "◎  Captura láser en tiempo real") {
            startActivity(Intent(this, CaptureActivity::class.java))
        }, Ui.pad(this))
        body.addView(Ui.subtitle(this, "Apoyá el celular o usá un trípode. Apuntá el láser a la fachada para marcar."))
        body.addView(Ui.heading(this, "PROYECTOS", 16f), Ui.pad(this, 24))
        body.addView(Ui.button(this, "▣  Imágenes / proyectos guardados") {
            startActivity(Intent(this, GalleryActivity::class.java))
        }, Ui.pad(this))
        body.addView(Ui.subtitle(this, "Abrí las fotos, tocá un punto para editar su ficha y exportá imagen o PDF."))
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            addView(body)
        }
        container.addView(scroll)
        setContentView(container)
    }

    private fun dp(v: Float): Int = (v * resources.displayMetrics.density + 0.5f).toInt()
}