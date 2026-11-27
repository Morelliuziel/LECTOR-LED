package com.laserfachadas.core

import org.json.JSONArray
import org.json.JSONObject

data class Marker(val x: Float, val y: Float) {
    init { require(x in 0f..1f && y in 0f..1f) }
}

data class InspectionPoint(
    val number: Int,
    val marker: Marker,
    var problem: String = "",
    var place: String = "",
    var description: String = ""
) {
    fun valid(): Boolean = problem.isNotBlank() && place.isNotBlank() && description.isNotBlank()
    fun toJson(): JSONObject = JSONObject()
        .put("number", number).put("x", marker.x.toDouble()).put("y", marker.y.toDouble())
        .put("problem", problem).put("place", place).put("description", description)

    companion object {
        fun fromJson(o: JSONObject): InspectionPoint = InspectionPoint(
            o.getInt("number"), Marker(o.getDouble("x").toFloat(), o.getDouble("y").toFloat()),
            o.getString("problem"), o.getString("place"), o.getString("description")
        )
    }
}

data class InspectionProject(
    val id: String,
    var name: String,
    val createdAt: Long,
    val points: MutableList<InspectionPoint>
) {
    fun validate(): Boolean = name.isNotBlank() && points.all { it.valid() } &&
        points.withIndex().all { (index, point) -> point.number == index + 1 }

    fun toJson(): JSONObject {
        val array = JSONArray()
        points.forEach { array.put(it.toJson()) }
        return JSONObject().put("version", 1).put("id", id).put("name", name)
            .put("createdAt", createdAt).put("points", array)
    }

    companion object {
        fun fromJson(json: JSONObject): InspectionProject {
            require(json.getInt("version") == 1) { "Versión de proyecto no admitida" }
            val arr = json.getJSONArray("points")
            val points = mutableListOf<InspectionPoint>()
            for (i in 0 until arr.length()) points.add(InspectionPoint.fromJson(arr.getJSONObject(i)))
            return InspectionProject(json.getString("id"), json.getString("name"), json.getLong("createdAt"), points)
        }
    }
}
