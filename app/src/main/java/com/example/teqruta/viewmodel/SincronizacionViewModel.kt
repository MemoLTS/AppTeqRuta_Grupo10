package com.example.teqruta.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.teqruta.data.AppContainer
import com.example.teqruta.data.remoto.SincronizadorRest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

// Lo que la pantalla de inicio muestra sobre la sincronización con el servidor.
data class EstadoSync(
    val enCurso: Boolean = false,
    val mensaje: String? = null,
    val esError: Boolean = false
)

// ViewModel delgado: dispara la sincronización y expone su estado. La lógica vive en
// SincronizadorRest, que sí tiene pruebas unitarias.
class SincronizacionViewModel(
    private val sincronizador: SincronizadorRest = AppContainer.sincronizador
) : ViewModel() {

    private val _estado = MutableStateFlow(EstadoSync())
    val estado: StateFlow<EstadoSync> = _estado.asStateFlow()

    fun sincronizar() {
        if (_estado.value.enCurso) return
        _estado.value = EstadoSync(enCurso = true)
        viewModelScope.launch {
            val resultado = sincronizador.sincronizar()
            _estado.value = EstadoSync(
                enCurso = false,
                mensaje = resultado.mensaje(),
                esError = !resultado.completa
            )
        }
    }
}
