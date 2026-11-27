package com.laserfachadas.core
data class Marker(val x: Float, val y: Float) {
 init { require(x in 0f..1f && y in 0f..1f) }
}
