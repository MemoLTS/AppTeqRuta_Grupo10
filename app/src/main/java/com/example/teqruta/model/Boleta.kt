package com.example.teqruta.model

import com.example.teqruta.ui.utils.Formato

// Boleta de pago que se genera desde el cotizador. Guarda una copia de los datos del momento (vehículo, emisor,
// kilómetros, peso y montos), así la boleta no cambia aunque después se edite el vehículo o el usuario.
data class Boleta(
    val id: Int,
    // Número correlativo visible, por ejemplo B-000001
    val numero: String,
    val emitidaMs: Long,
    val emisorId: Int,
    val emisorNombre: String,
    val patente: String,
    val vehiculoDescripcion: String,
    // Conductor asignado al vehículo (null si el vehículo no tiene conductor)
    val conductorNombre: String?,
    val kilometros: Double,
    val pesoKg: Double,
    val costoCombustibleClp: Int,
    val costoPesoClp: Int,
    val subtotalClp: Int,
    val pagoConductorClp: Int,
    val totalClp: Int
) {
    companion object {
        fun formatearNumero(id: Int): String = "B-" + id.toString().padStart(6, '0')

        // Arma la boleta (sin id definitivo) a partir de una cotización. El id y el número los asigna el repositorio.
        fun desde(
            cotizacion: CotizacionPedido,
            vehiculo: Vehiculo,
            emisor: Usuario,
            conductor: Usuario?,
            emitidaMs: Long
        ) = Boleta(
            id = 0, numero = "", emitidaMs = emitidaMs, emisorId = emisor.id, emisorNombre = emisor.nombre,
            patente = vehiculo.patente, vehiculoDescripcion = vehiculo.descripcion, conductorNombre = conductor?.nombre,
            kilometros = cotizacion.kilometros, pesoKg = cotizacion.pesoKg,
            costoCombustibleClp = cotizacion.costoCombustibleClp, costoPesoClp = cotizacion.costoPesoClp,
            subtotalClp = cotizacion.subtotalClp, pagoConductorClp = cotizacion.pagoConductorClp,
            totalClp = cotizacion.totalClp
        )
    }
}

// Texto del documento: es lo que se muestra, se comparte y se imprime. Un solo lugar para el formato.
object DocumentoBoleta {
    fun texto(b: Boleta): String = buildString {
        appendLine("TEQRUTA LOGÍSTICA SpA")
        appendLine("BOLETA DE PAGO ${b.numero}")
        appendLine("Fecha: ${Formato.fechaHora(b.emitidaMs)}")
        appendLine("Emitida por: ${b.emisorNombre}")
        appendLine("--------------------------------")
        appendLine("Vehículo: ${b.patente} · ${b.vehiculoDescripcion}")
        appendLine("Conductor: ${b.conductorNombre ?: "Sin conductor asignado"}")
        appendLine("Kilometraje: ${Formato.km(b.kilometros)}")
        appendLine("Peso de la carga: ${Formato.kg(b.pesoKg)}")
        appendLine("--------------------------------")
        appendLine("Combustible: ${Formato.clp(b.costoCombustibleClp)}")
        appendLine("Recargo por peso: ${Formato.clp(b.costoPesoClp)}")
        appendLine("Subtotal: ${Formato.clp(b.subtotalClp)}")
        appendLine("Pago al conductor: ${Formato.clp(b.pagoConductorClp)}")
        appendLine("TOTAL A PAGAR: ${Formato.clp(b.totalClp)}")
        appendLine("--------------------------------")
        append("Documento académico con datos ficticios. No es un documento tributario.")
    }
}
