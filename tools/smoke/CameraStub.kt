package androidx.camera.core
import android.graphics.Rect
import java.nio.ByteBuffer
interface ImageProxy {
  val planes: Array<Plane>
  val cropRect: Rect
  val imageInfo: Info
  interface Plane { val buffer: ByteBuffer; val rowStride: Int; val pixelStride: Int }
  interface Info { val timestamp: Long; val rotationDegrees: Int }
}
