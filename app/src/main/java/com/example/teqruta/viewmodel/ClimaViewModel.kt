package com.example.teqruta.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.teqruta.data.AppContainer
import com.example.teqruta.data.remoto.ApiClima
import com.example.teqruta.data.remoto.ResultadoApi
import com.example.teqruta.model.Clima
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class EstadoClima(
    val cargando: Boolean = false,
    val clima: Clima? = null,
    val error: String? = null
)

// Clima del destino de un traslado (API externa). Un fallo aquí solo oculta la tarjeta del clima:
// nunca afecta a los traslados ni a la sincronización.
class ClimaViewModel(private val api: ApiClima = AppContainer.apiClima) : ViewModel() {
    private val _estado = MutableStateFlow(EstadoClima())
    val estado: StateFlow<EstadoClima> = _estado.asStateFlow()

    fun cargar(ciudad: String) {
        if (ciudad.isBlank()) {
            _estado.value = EstadoClima()
            return
        }
        _estado.value = EstadoClima(cargando = true)
        viewModelScope.launch {
            _estado.value = when (val r = api.obtenerClima(ciudad)) {
                is ResultadoApi.Exito -> EstadoClima(clima = r.valor)
                is ResultadoApi.Error -> EstadoClima(error = r.mensaje)
            }
        }
    }
}
