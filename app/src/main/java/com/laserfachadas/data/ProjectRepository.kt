package com.laserfachadas.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.exifinterface.media.ExifInterface
import com.laserfachadas.core.InspectionProject
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets
import java.util.UUID

class ProjectRepository(context: Context) {
    private val root = File(context.filesDir, "inspections").apply { mkdirs() }

    fun create(name: String, points: MutableList<com.laserfachadas.core.InspectionPoint>, image: Bitmap): InspectionProject {
        val project = InspectionProject(UUID.randomUUID().toString(), name.trim(), System.currentTimeMillis(), points)
        require(project.validate()) { "Campos incompletos" }
        val dir = folder(project.id)
        require(dir.mkdirs()) { "No se pudo crear la carpeta del proyecto" }
        try {
            val pending = File(dir, "photo.tmp")
            FileOutputStream(pending).use { stream ->
                require(image.compress(Bitmap.CompressFormat.JPEG, 94, stream)) { "Error al codificar foto" }
                stream.fd.sync()
            }
            require(pending.renameTo(File(dir, "photo.jpg"))) { "No se pudo finalizar foto" }
            update(project)
            return project
        } catch (error: Exception) {
            dir.deleteRecursively()
            throw error
        }
    }

    fun update(project: InspectionProject) {
        require(project.validate()) { "Campos incompletos" }
        val dir = folder(project.id)
        require(dir.isDirectory && File(dir, "photo.jpg").isFile) { "Proyecto inexistente" }
        val pending = File(dir, "data.tmp")
        FileOutputStream(pending).use { output ->
            output.write(project.toJson().toString(2).toByteArray(StandardCharsets.UTF_8))
            output.fd.sync()
        }
        val finalFile = File(dir, "data.json")
        // Atomic replacement on the same filesystem: rename over the existing file.
        require(pending.renameTo(finalFile)) { "Error al actualizar datos" }
    }

    fun find(id: String): InspectionProject {
        require(id.matches(Regex("[0-9a-fA-F-]{36}"))) { "Identificador inválido" }
        return InspectionProject.fromJson(JSONObject(File(folder(id), "data.json").readText()))
    }

    fun all(): List<InspectionProject> = root.listFiles().orEmpty()
        .filter { it.isDirectory && File(it, "data.json").isFile && File(it, "photo.jpg").isFile }
        .mapNotNull { dir -> runCatching { find(dir.name) }.getOrNull() }
        .sortedByDescending { it.createdAt }

    fun thumbnail(project: InspectionProject): Bitmap? {
        val imageFile = File(folder(project.id), "photo.jpg")
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(imageFile.absolutePath, bounds)
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 320) sample *= 2
        return BitmapFactory.decodeFile(imageFile.absolutePath,
            BitmapFactory.Options().apply { inSampleSize = sample })
    }

    fun image(project: InspectionProject): Bitmap =
        BitmapFactory.decodeFile(File(folder(project.id), "photo.jpg").absolutePath)
            ?: throw IllegalStateException("No se puede abrir la fotografía")

    private fun folder(id: String) = File(root, id)

    companion object {
        // Respect the EXIF orientation recorded by CameraX and downsample very large photos.
        fun decodeCapturedPhoto(file: File, maxEdge: Int = 2800): Bitmap {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / sample > maxEdge) sample *= 2
            val options = BitmapFactory.Options().apply { inSampleSize = sample }
            var bitmap = BitmapFactory.decodeFile(file.absolutePath, options)
                ?: throw IllegalStateException("La cámara no generó una imagen válida")
            val exif = ExifInterface(file.absolutePath)
            val transform = Matrix()
            when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> transform.postRotate(90f)
                ExifInterface.ORIENTATION_ROTATE_180 -> transform.postRotate(180f)
                ExifInterface.ORIENTATION_ROTATE_270 -> transform.postRotate(270f)
                ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> transform.postScale(-1f, 1f)
                ExifInterface.ORIENTATION_FLIP_VERTICAL -> transform.postScale(1f, -1f)
                ExifInterface.ORIENTATION_TRANSPOSE -> { transform.postRotate(90f); transform.postScale(-1f, 1f) }
                ExifInterface.ORIENTATION_TRANSVERSE -> { transform.postRotate(270f); transform.postScale(-1f, 1f) }
            }
            if (!transform.isIdentity) {
                val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, transform, true)
                if (rotated !== bitmap) bitmap.recycle()
                bitmap = rotated
            }
            return bitmap
        }
    }
}
