package com.example.teqruta.model

// Clima actual de una ciudad, obtenido de la API externa Open-Meteo (no es de nuestros microservicios).
data class Clima(
    val ciudad: String,
    val temperaturaC: Double,
    val vientoKmh: Double,
    val codigo: Int
) {
    // Código WMO del clima -> texto corto para mostrar
    val descripcion: String
        get() = when (codigo) {
            0 -> "Despejado"
            1, 2 -> "Parcialmente nublado"
            3 -> "Nublado"
            45, 48 -> "Niebla"
            in 51..57 -> "Llovizna"
            in 61..67, in 80..82 -> "Lluvia"
            in 71..77, 85, 86 -> "Nieve"
            in 95..99 -> "Tormenta"
            else -> "Sin información"
        }

    // La lluvia, la nieve, la niebla y la tormenta pueden alargar un viaje por carretera
    val advertencia: Boolean
        get() = codigo in listOf(45, 48) || codigo in 51..67 || codigo in 71..99
}
