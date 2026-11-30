package com.example.teqruta.viewmodel

import com.example.teqruta.data.remoto.ApiClima
import com.example.teqruta.data.remoto.ResultadoApi
import com.example.teqruta.data.remoto.TipoErrorApi
import com.example.teqruta.model.Clima
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

// Se usa MockK para simular la API externa: no hace falta internet y se verifica con qué ciudad se la llamó.
class ClimaViewModelTest {
    @get:Rule val reglaDispatcher = ReglaDispatcherPrincipal()

    private val api = mockk<ApiClima>()

    @Test
    fun `carga el clima de la ciudad del destino`() {
        coEvery { api.obtenerClima("Chillán") } returns ResultadoApi.Exito(Clima("Chillán", 18.5, 12.0, 3))
        val vm = ClimaViewModel(api)
        vm.cargar("Chillán")
        assertEquals(18.5, vm.estado.value.clima!!.temperaturaC, 0.0)
        assertFalse(vm.estado.value.cargando)
        assertNull(vm.estado.value.error)
        coVerify(exactly = 1) { api.obtenerClima("Chillán") }
    }

    @Test
    fun `si la API externa falla muestra el error y no rompe`() {
        coEvery { api.obtenerClima(any()) } returns ResultadoApi.Error(TipoErrorApi.SIN_CONEXION, "sin red")
        val vm = ClimaViewModel(api)
        vm.cargar("Chillán")
        assertNull(vm.estado.value.clima)
        assertNotNull(vm.estado.value.error)
    }

    @Test
    fun `una ciudad vacia limpia el estado sin llamar a la API`() {
        val vm = ClimaViewModel(api)
        vm.cargar("  ")
        assertNull(vm.estado.value.clima)
        coVerify(exactly = 0) { api.obtenerClima(any()) }
    }
}
