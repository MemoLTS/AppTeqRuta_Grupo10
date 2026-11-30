package com.example.teqruta.model

import kotlin.math.roundToInt

// Resultado de cotizar un pedido con un vehículo.
data class CotizacionPedido(
    val kilometros: Double,
    val pesoKg: Double,
    // kilómetros × costo de combustible por km del vehículo
    val costoCombustibleClp: Int,
    // peso × costo extra por kg del vehículo
    val costoPesoClp: Int,
    // Pago aparte al conductor: monto en CLP ingresado en el formulario (no es parte del costo del vehículo)
    val pagoConductorClp: Int,
    // Costo del pedido (combustible + peso) sin el pago al conductor
    val subtotalClp: Int,
    // Total a considerar = subtotal + pago al conductor
    val totalClp: Int
)

// Calcula cuánto costará un pedido con los datos registrados en el vehículo (se ingresan al crear el vehículo).
// Solo se ingresan el kilometraje y, si el pedido lo tiene, el peso de la carga:
//   costo de combustible = km × costo de combustible por km
//   recargo por peso      = peso (kg) × costo extra por kg
//   subtotal              = combustible + recargo por peso
//   pago al conductor     = monto ingresado en el formulario (aparte)
//   total                 = subtotal + pago al conductor
// Es el único lugar donde se calcula una cotización (la pantalla no calcula nada).
object CotizadorPedido {
    const val MAX_KM = 5_000.0
    const val MAX_KG = 100_000.0
    const val MAX_PAGO_CONDUCTOR = 10_000_000.0

    fun validarKilometros(valor: String): String? {
        val n = ValidadorCatalogo.parsearDecimal(valor) ?: return "Ingresa el kilometraje"
        return when {
            n <= 0.0 -> "Debe ser mayor a 0"
            n > MAX_KM -> "Máximo 5.000 km"
            else -> null
        }
    }

    // El peso es opcional: en blanco equivale a 0 kg
    fun validarPeso(valor: String): String? {
        if (valor.isBlank()) return null
        val n = ValidadorCatalogo.parsearDecimal(valor) ?: return "Ingresa un número válido"
        return when {
            n < 0.0 -> "No puede ser negativo"
            n > MAX_KG -> "Máximo 100.000 kg"
            else -> null
        }
    }

    // El pago al conductor es opcional (en blanco = 0), en pesos y se ingresa en el formulario
    fun validarPagoConductor(valor: String): String? {
        if (valor.isBlank()) return null
        val n = ValidadorCatalogo.parsearDecimal(valor) ?: return "Ingresa un monto válido"
        return when {
            n < 0.0 -> "No puede ser negativo"
            n > MAX_PAGO_CONDUCTOR -> "Máximo 10.000.000"
            else -> null
        }
    }

    fun cotizar(
        vehiculo: Vehiculo,
        kilometros: Double,
        pesoKg: Double = 0.0,
        pagoConductorClp: Int = 0
    ): CotizacionPedido {
        require(kilometros > 0.0) { "El kilometraje debe ser mayor a 0" }
        require(pesoKg >= 0.0) { "El peso no puede ser negativo" }
        require(pagoConductorClp >= 0) { "El pago al conductor no puede ser negativo" }
        val combustible = (kilometros * vehiculo.costoCombustiblePorKmClp).roundToInt()
        val peso = (pesoKg * vehiculo.costoExtraPorKgClp).roundToInt()
        val subtotal = combustible + peso
        return CotizacionPedido(kilometros, pesoKg, combustible, peso, pagoConductorClp, subtotal, subtotal + pagoConductorClp)
    }
}
