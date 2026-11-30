package com.example.teqruta.model

// Entidades que mantiene el administrador. Ninguna se borra: se desactivan (activo = false)
// para que los traslados ya registrados conserven sus referencias y el historial sea auditable.
// Un id = 0 indica un registro nuevo que aún no se guardó.

enum class TipoVehiculo(val etiqueta: String) {
    EMPRESA("Asignado por la empresa"),
    PARTICULAR("Propio")
}

// Un vehículo pertenece a un usuario (usuarioId) y se identifica por su patente. Los usuarios son
// independientes: no guardan datos del vehículo, es el vehículo quien apunta a su usuario.
// Registra dos valores por kilómetro (CLP/km, admiten decimales):
//  - costoCombustiblePorKmClp: lo que gasta en combustible por km.
//  - costoTransportePorKmClp: lo que cobra por el transporte por km. Es la base del costo de cada
//    traslado: distancia oficial del tramo × costo de transporte por km.
// Regla: el costo de combustible nunca puede ser mayor que el costo de transporte.
// El vehículo es "propio" (PARTICULAR) o "asignado por la empresa" (EMPRESA); usuarioId es el usuario al que está
// asignado y ultimoUsuarioId, opcional, quién lo usó antes. costoExtraPorKgClp es el recargo por kg de carga.
data class Vehiculo(
    val id: Int,
    val usuarioId: Int,
    val patente: String,
    val descripcion: String,
    val tipo: TipoVehiculo,
    val costoCombustiblePorKmClp: Double,
    val costoTransportePorKmClp: Double,
    val activo: Boolean = true,
    // Recargo por peso: CLP por kilogramo de carga (0 si no aplica). Se usa al cotizar un pedido.
    val costoExtraPorKgClp: Double = 0.0,
    // Último usuario que usó el vehículo (opcional): clave foránea a un usuario, sin importar su rol
    val ultimoUsuarioId: Int? = null
) {
    // Lo que queda por km después de pagar el combustible
    val margenPorKmClp: Double get() = costoTransportePorKmClp - costoCombustiblePorKmClp
}

enum class TipoUbicacion(val etiqueta: String) {
    SEDE("Sede"),
    CLIENTE("Cliente (bodega / terminal / centro de acopio)")
}

data class Ubicacion(
    val id: Int,
    val nombre: String,
    val ciudad: String,
    val direccion: String,
    val tipo: TipoUbicacion,
    val activa: Boolean = true
)

// Tramo oficial entre dos ubicaciones: distancia y peajes de referencia.
// Vale en ambos sentidos (A→B y B→A).
data class Tramo(
    val id: Int,
    val origenId: Int,
    val destinoId: Int,
    val distanciaKm: Double,
    val peajeClp: Int,
    val activo: Boolean = true
) {
    fun conecta(a: Int, b: Int): Boolean =
        (origenId == a && destinoId == b) || (origenId == b && destinoId == a)
}
