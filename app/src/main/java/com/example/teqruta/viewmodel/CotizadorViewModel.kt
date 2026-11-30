package com.example.teqruta.viewmodel

import androidx.lifecycle.ViewModel
import com.example.teqruta.data.AppContainer
import com.example.teqruta.data.RepositorioDatos
import com.example.teqruta.model.CotizacionPedido
import com.example.teqruta.model.CotizadorPedido
import com.example.teqruta.model.PoliticaAcceso
import com.example.teqruta.model.Rol
import com.example.teqruta.model.ValidadorCatalogo
import com.example.teqruta.model.Usuario
import com.example.teqruta.model.Vehiculo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class EstadoCotizador(
    val vehiculoId: Int? = null,
    val kilometros: String = "",
    val pesoKg: String = "",
    // Pago aparte al conductor (CLP, opcional): se ingresa en el formulario
    val pagoConductor: String = "",
    val errores: Map<String, String> = emptyMap(),
    val cotizacion: CotizacionPedido? = null
)

// Cotizador de pedidos: se elige un vehículo (los costos ya están registrados en él), se ingresa el kilometraje
// (y el peso si corresponde) y se muestra el costo. El cálculo vive en CotizadorPedido.
class CotizadorViewModel(
    private val repo: RepositorioDatos = AppContainer.repositorio
) : ViewModel() {

    private val _estado = MutableStateFlow(EstadoCotizador())
    val estado: StateFlow<EstadoCotizador> = _estado.asStateFlow()

    // Un técnico cotiza solo con los vehículos que le pertenecen; los demás perfiles, con cualquier vehículo activo
    fun vehiculosDisponibles(actor: Usuario): List<Vehiculo> = repo.vehiculos.value.filter {
        it.activo && (!actor.rol.esOperativo || PoliticaAcceso.esVehiculoDe(actor, it))
    }

    fun onVehiculoChange(id: Int) = _estado.update { it.copy(vehiculoId = id, cotizacion = null, errores = it.errores - "vehiculo") }

    fun onKilometrosChange(valor: String) =
        _estado.update { it.copy(kilometros = valor, cotizacion = null, errores = it.errores - "kilometros") }

    fun onPesoChange(valor: String) =
        _estado.update { it.copy(pesoKg = valor, cotizacion = null, errores = it.errores - "peso") }

    fun onPagoConductorChange(valor: String) =
        _estado.update { it.copy(pagoConductor = valor, cotizacion = null, errores = it.errores - "pagoConductor") }

    fun limpiar() { _estado.value = EstadoCotizador() }

    // Retorna true si se pudo calcular
    fun cotizar(actor: Usuario): Boolean {
        val e = _estado.value
        val vehiculo = vehiculosDisponibles(actor).firstOrNull { it.id == e.vehiculoId }
        val errores = buildMap<String, String> {
            if (vehiculo == null) put("vehiculo", "Selecciona un vehículo")
            CotizadorPedido.validarKilometros(e.kilometros)?.let { put("kilometros", it) }
            CotizadorPedido.validarPeso(e.pesoKg)?.let { put("peso", it) }
            CotizadorPedido.validarPagoConductor(e.pagoConductor)?.let { put("pagoConductor", it) }
        }
        if (errores.isNotEmpty() || vehiculo == null) {
            _estado.update { it.copy(errores = errores, cotizacion = null) }
            return false
        }
        val km = ValidadorCatalogo.parsearDecimal(e.kilometros)!!
        val peso = ValidadorCatalogo.parsearDecimal(e.pesoKg) ?: 0.0
        val pago = Math.round(ValidadorCatalogo.parsearDecimal(e.pagoConductor) ?: 0.0).toInt()
        _estado.update { it.copy(errores = emptyMap(), cotizacion = CotizadorPedido.cotizar(vehiculo, km, peso, pago)) }
        return true
    }
}
