package test
import android.graphics.Rect
import androidx.camera.core.ImageProxy
import com.laserfachadas.vision.LaserDetector
import java.nio.ByteBuffer
class Plane(override val buffer: ByteBuffer, override val rowStride:Int, override val pixelStride:Int=1):ImageProxy.Plane
class Info(override val timestamp: Long, override val rotationDegrees:Int): ImageProxy.Info
class Fake(override val planes:Array<ImageProxy.Plane>, override val cropRect: Rect, override val imageInfo:ImageProxy.Info):ImageProxy
fun frame(num:Int, withLaser:Boolean, laserX:Int=16): Fake {
 val w=32; val h=32
 val y=ByteArray(w*h){40.toByte()}; val u=ByteArray(w*h/4){128.toByte()}; val v=ByteArray(w*h/4){128.toByte()}
 if(withLaser) for(yy in 15..19) for(xx in laserX..laserX+4) {
  y[yy*w+xx]=160.toByte()
  u[(yy/2)*(w/2)+xx/2]=90.toByte();v[(yy/2)*(w/2)+xx/2]=210.toByte()
 }
 return Fake(arrayOf(Plane(ByteBuffer.wrap(y),w),Plane(ByteBuffer.wrap(u),w/2),Plane(ByteBuffer.wrap(v),w/2)), Rect(0,0,w,h),Info(1_000_000_000L + num*33_333_333L,90))
}
fun main() {
 val detector=LaserDetector()
 repeat(8){check(detector.analyze(frame(it,false))==null)}
 val first=detector.analyze(frame(8,true))
 check(first!=null){"No detectó destello inicial"}
 check(first.point.x in .35f.. .65f) { "X rotated: ${first.point.x}" }
 check(first.point.y in .4f.. .8f) { "Y rotated: ${first.point.y}" }
 check(detector.analyze(frame(9,true,22))==null){"Generó estela del láser en movimiento"}
 check(detector.analyze(frame(10,false))==null)
 check(detector.analyze(frame(11,false))==null)
 check(detector.analyze(frame(12,true))!=null){"No rearmó tras 2 frames"}
 check(LaserDetector.rotateNormalized(.2f,.3f,0).x==.2f)
 check(LaserDetector.rotateNormalized(.2f,.3f,90).x==.7f)
 check(LaserDetector.rotateNormalized(.2f,.3f,180).y==.7f)
 check(LaserDetector.rotateNormalized(.2f,.3f,270).x==.3f)
 println("OK: destello; anti-estela; rearmado; rotaciones 0/90/180/270")
}
