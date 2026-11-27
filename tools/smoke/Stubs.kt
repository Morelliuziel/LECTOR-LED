package android.graphics
class Rect(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    fun width(): Int = right-left
    fun height(): Int = bottom-top
}
