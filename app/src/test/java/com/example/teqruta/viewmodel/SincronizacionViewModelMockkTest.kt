package com.example.teqruta.viewmodel

import com.example.teqruta.data.remoto.ResultadoApi
import com.example.teqruta.data.remoto.ResultadoSincronizacion
import com.example.teqruta.data.remoto.SincronizadorRest
import com.example.teqruta.data.remoto.TipoErrorApi
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

// El SincronizadorRest se reemplaza por un mock (MockK): se prueba solo lo que hace el ViewModel con su resultado.
class SincronizacionViewModelMockkTest {
    @get:Rule val reglaDispatcher = ReglaDispatcherPrincipal()

    private val sincronizador = mockk<SincronizadorRest>()

    @Test
    fun `al iniciar no hay mensaje ni sincronizacion en curso`() {
        val vm = SincronizacionViewModel(sincronizador)
        assertFalse(vm.estado.value.enCurso)
        assertNull(vm.estado.value.mensaje)
    }

    @Test
    fun `una sincronizacion completa muestra el mensaje sin marcar error`() {
        coEvery { sincronizador.sincronizar() } returns ResultadoSincronizacion(trasladosEnviados = 2)
        val vm = SincronizacionViewModel(sincronizador)
        vm.sincronizar()
        assertFalse(vm.estado.value.enCurso)
        assertFalse(vm.estado.value.esError)
        assertTrue(vm.estado.value.mensaje!!.contains("2 traslado(s)"))
        coVerify(exactly = 1) { sincronizador.sincronizar() }
    }

    @Test
    fun `una sincronizacion con error marca el estado como error`() {
        coEvery { sincronizador.sincronizar() } returns
            ResultadoSincronizacion(error = ResultadoApi.Error(TipoErrorApi.SIN_CONEXION, "sin red"))
        val vm = SincronizacionViewModel(sincronizador)
        vm.sincronizar()
        assertTrue(vm.estado.value.esError)
        assertTrue(vm.estado.value.mensaje!!.contains("Sin conexión"))
    }

    @Test
    fun `una sincronizacion parcial tambien es error`() {
        coEvery { sincronizador.sincronizar() } returns ResultadoSincronizacion(trasladosEnviados = 1, trasladosConError = 1)
        val vm = SincronizacionViewModel(sincronizador)
        vm.sincronizar()
        assertEquals(true, vm.estado.value.esError)
    }
}
