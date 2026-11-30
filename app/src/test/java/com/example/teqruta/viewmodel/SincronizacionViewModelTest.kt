package com.example.teqruta.viewmodel

import com.example.teqruta.data.AlmacenSyncMemoria
import com.example.teqruta.data.ApiFalsa
import com.example.teqruta.data.persistenciaDePrueba
import com.example.teqruta.data.remoto.ResultadoApi
import com.example.teqruta.data.remoto.SincronizadorRest
import com.example.teqruta.data.remoto.TipoErrorApi
import com.example.teqruta.data.repositorioDePrueba
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class SincronizacionViewModelTest {

    @get:Rule val principal = ReglaDispatcherPrincipal()

    private val api = ApiFalsa()
    private val repo = repositorioDePrueba(persistenciaDePrueba())
    private val vm = SincronizacionViewModel(SincronizadorRest(api, repo, AlmacenSyncMemoria(), reloj = { 0L }))

    @Test fun `al comenzar no hay mensaje ni sincronizacion en curso`() {
        assertEquals(EstadoSync(), vm.estado.value)
    }

    @Test fun `una sincronizacion exitosa muestra el mensaje sin error`() {
        vm.sincronizar()
        val e = vm.estado.value
        assertFalse(e.enCurso)
        assertFalse(e.esError)
        assertNotNull(e.mensaje)
        assertTrue(api.usuariosEnviados.isNotEmpty())
    }

    @Test fun `sin conexion muestra un error entendible`() {
        api.usuarios = ResultadoApi.Error(TipoErrorApi.SIN_CONEXION, "sin red")
        api.respuestaEnvioUsuario = { ResultadoApi.Error(TipoErrorApi.SIN_CONEXION, "sin red") }
        vm.sincronizar()
        val e = vm.estado.value
        assertTrue(e.esError)
        assertTrue(e.mensaje!!.contains("Sin conexión"))
        assertFalse(e.enCurso)
    }

    @Test fun `token invalido se explica`() {
        api.respuestaEnvioUsuario = { ResultadoApi.Error(TipoErrorApi.NO_AUTORIZADO, "401", 401) }
        vm.sincronizar()
        assertTrue(vm.estado.value.mensaje!!.contains("token"))
        assertTrue(vm.estado.value.esError)
    }

    @Test fun `un segundo intento despues de un error puede tener exito`() {
        api.respuestaEnvioUsuario = { ResultadoApi.Error(TipoErrorApi.SIN_CONEXION, "sin red") }
        vm.sincronizar()
        assertTrue(vm.estado.value.esError)
        api.respuestaEnvioUsuario = { ResultadoApi.Exito(Unit) }
        vm.sincronizar()
        assertFalse(vm.estado.value.esError)
    }

    @Test fun `el mensaje anterior se reemplaza en cada sincronizacion`() {
        vm.sincronizar()
        val primero = vm.estado.value.mensaje
        vm.sincronizar()
        assertEquals("Todo está al día.", vm.estado.value.mensaje)
        assertTrue(primero != vm.estado.value.mensaje)
    }
}
