package com.laserfachadas.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.util.Size
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.core.UseCaseGroup
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import com.laserfachadas.core.Marker
import com.laserfachadas.vision.LaserDetector
import java.io.File
import java.util.UUID
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class CaptureActivity : ComponentActivity() {
    private val points = mutableListOf<Marker>()
    private val detector = LaserDetector()
    private val analysisExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    private lateinit var previewView: PreviewView
    private lateinit var overlay: MarkerOverlayView
    private lateinit var counter: TextView
    private lateinit var status: TextView
    private lateinit var finishButton: android.widget.Button
    private var imageCapture: ImageCapture? = null
    @Volatile private var finishing = false
    private var started = false

    private val cameraPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startCamera() else {
            Ui.toast(this, "La cámara necesita permiso para detectar el láser")
            finish()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = Ui.column(this)
        root.addView(Ui.header(this, "Captura láser"))
        val imageArea = FrameLayout(this).apply { setBackgroundColor(0xFF03060A.toInt()) }
        previewView = PreviewView(this).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
        overlay = MarkerOverlayView(this)
        imageArea.addView(previewView, FrameLayout.LayoutParams(-1, -1))
        imageArea.addView(overlay, FrameLayout.LayoutParams(-1, -1))
        counter = TextView(this).apply {
            text = "Puntos: 0"
            textSize = 15f
            setTextColor(Ui.TEXT)
            setBackgroundColor(0xCC101827.toInt())
            setPadding(dp(14f), dp(9f), dp(14f), dp(9f))
        }
        imageArea.addView(counter, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.END))
        status = TextView(this).apply {
            text = "Calibrando cámara…"
            textSize = 13f
            setTextColor(Ui.TEXT)
            setBackgroundColor(0xCC101827.toInt())
            setPadding(dp(10f), dp(8f), dp(10f), dp(8f))
        }
        imageArea.addView(status, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
        root.addView(imageArea, LinearLayout.LayoutParams(-1, 0, 1f))
        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12f), dp(8f), dp(12f), dp(12f))
        }
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row.addView(Ui.button(this, "↶ Deshacer último punto") { removeLast() }, LinearLayout.LayoutParams(0, dp(52f), 1f))
        row.addView(Ui.button(this, "Limpiar todo", danger = true) { clearAll() }, LinearLayout.LayoutParams(0, dp(52f), 1f))
        controls.addView(row)
        finishButton = Ui.button(this, "Finalizar y completar ficha") { capturePhoto() }
        controls.addView(finishButton, Ui.pad(this))
        root.addView(controls)
        setContentView(root)
        if (checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) startCamera()
        else cameraPermission.launch(Manifest.permission.CAMERA)
    }

    private fun startCamera() {
        if (started || isFinishing) return
        started = true
        // Wait for measured dimensions; ViewPort is null before layout.
        if (previewView.width > 0 && previewView.height > 0) bindCamera()
        else previewView.addOnLayoutChangeListener(object : View.OnLayoutChangeListener {
            override fun onLayoutChange(view: View, left: Int, top: Int, right: Int, bottom: Int,
                                        oldLeft: Int, oldTop: Int, oldRight: Int, oldBottom: Int) {
                if (right > left && bottom > top) {
                    previewView.removeOnLayoutChangeListener(this)
                    bindCamera()
                }
            }
        })
    }

    private fun bindCamera() {
            val future = ProcessCameraProvider.getInstance(this)
            future.addListener({
                try {
                    val provider = future.get()
                    val preview = Preview.Builder().build().apply {
                        setSurfaceProvider(previewView.surfaceProvider)
                    }
                    val analysisResolution = ResolutionSelector.Builder()
                        .setAspectRatioStrategy(AspectRatioStrategy.RATIO_16_9_FALLBACK_AUTO_STRATEGY)
                        .setResolutionStrategy(ResolutionStrategy(Size(1280, 720),
                            ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER))
                        .build()
                    val analysis = ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_YUV_420_888)
                        .setResolutionSelector(analysisResolution)
                        .build()
                    imageCapture = ImageCapture.Builder()
                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                        .build()
                    analysis.setAnalyzer(analysisExecutor) { proxy ->
                        try {
                            if (!finishing) {
                                val result = detector.analyze(proxy)
                                if (result != null) {
                                    runOnUiThread {
                                        if (!finishing && points.size < 300) {
                                            points.add(result.point)
                                            refresh()
                                        }
                                    }
                                }
                            }
                        } catch (_: Exception) {
                            // A malformed single frame must not crash the live camera.
                        } finally {
                            proxy.close()
                        }
                    }
                    val viewPort = previewView.viewPort
                        ?: throw IllegalStateException("No se pudo configurar el visor")
                    val group = UseCaseGroup.Builder().setViewPort(viewPort)
                        .addUseCase(preview).addUseCase(analysis)
                        .addUseCase(imageCapture!!).build()
                    provider.unbindAll()
                    provider.bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, group)
                    status.text = "Listo: dejá la cámara fija y señalá los puntos."
                } catch (error: Exception) {
                    status.text = "No se pudo abrir la cámara"
                    Ui.toast(this, "Error de cámara: ${error.localizedMessage}")
                }
            }, mainExecutor)
    }

    private fun refresh() {
        overlay.points = points
        counter.text = "Puntos: ${points.size}"
        if (!finishing) status.text = if (points.isEmpty()) "Enfocá la fachada y señalá con el láser." else "Punto ${points.size} registrado. Continuá o finalizá."
    }

    private fun removeLast() {
        if (finishing) return
        if (points.isNotEmpty()) points.removeAt(points.lastIndex)
        refresh()
    }

    private fun clearAll() {
        if (finishing) return
        points.clear()
        refresh()
    }

    private fun capturePhoto() {
        if (finishing) return
        val capture = imageCapture ?: run {
            Ui.toast(this, "La cámara todavía no está disponible"); return
        }
        finishing = true
        finishButton.isEnabled = false
        status.text = "Guardando imagen base…"
        val file = File(cacheDir, "laser_capture_${UUID.randomUUID()}.jpg")
        val options = ImageCapture.OutputFileOptions.Builder(file).build()
        capture.takePicture(options, mainExecutor, object : ImageCapture.OnImageSavedCallback {
            override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                val coords = FloatArray(points.size * 2)
                points.forEachIndexed { i, point ->
                    coords[i * 2] = point.x
                    coords[i * 2 + 1] = point.y
                }
                startActivity(Intent(this@CaptureActivity, ReviewActivity::class.java)
                    .putExtra("photo", file.absolutePath)
                    .putExtra("points", coords))
                finish()
            }

            override fun onError(exception: ImageCaptureException) {
                file.delete()
                finishing = false
                finishButton.isEnabled = true
                status.text = "No se pudo tomar la foto. Intentá de nuevo."
                Ui.toast(this@CaptureActivity, "Error de captura: ${exception.message}")
            }
        })
    }

    override fun onDestroy() {
        finishing = true
        analysisExecutor.shutdown()
        super.onDestroy()
    }
    private fun dp(value: Float): Int = (value * resources.displayMetrics.density + 0.5f).toInt()
}
