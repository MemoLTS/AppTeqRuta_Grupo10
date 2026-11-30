package com.example.teqruta.data.remoto

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ResultadoSincronizacionTest {

    @Test
    fun `sin cambios dice que todo esta al dia`() {
        val r = ResultadoSincronizacion()
        assertTrue(r.completa)
        assertEquals("Todo está al día.", r.mensaje())
    }

    @Test
    fun `una sincronizacion exitosa resume lo enviado y lo recibido`() {
        val m = ResultadoSincronizacion(trasladosEnviados = 2, registrosRecibidos = 5).mensaje()
        assertTrue(m.contains("2 traslado(s)"))
        assertTrue(m.contains("5 registro(s)"))
    }

    @Test
    fun `cuenta tambien los registros de catalogo enviados y eliminados`() {
        val r = ResultadoSincronizacion(registrosEnviados = 4, registrosEliminados = 2)
        assertTrue(r.completa)
        assertTrue(r.mensaje().contains("4 registro(s) de catálogo"))
        assertTrue(r.mensaje().contains("2 eliminado(s)"))
    }

    @Test
    fun `una eliminacion sola ya no es todo al dia`() {
        assertFalse(ResultadoSincronizacion(registrosEliminados = 1).mensaje() == "Todo está al día.")
    }

    @Test
    fun `un usuario o vehiculo rechazado por el servidor hace la sincronizacion parcial`() {
        val r = ResultadoSincronizacion(registrosEnviados = 3, registrosConError = 1)
        assertFalse(r.completa)
        assertTrue(r.mensaje().contains("1 registro(s) con problemas"))
        assertTrue(r.mensaje().contains("3 registro(s) enviado(s)"))
    }

    @Test
    fun `sin conexion tranquiliza al usuario`() {
        val r = ResultadoSincronizacion(error = ResultadoApi.Error(TipoErrorApi.SIN_CONEXION, "x"))
        assertFalse(r.completa)
        assertTrue(r.mensaje().contains("siguen guardados"))
    }

    @Test
    fun `un token invalido se explica`() {
        val r = ResultadoSincronizacion(error = ResultadoApi.Error(TipoErrorApi.NO_AUTORIZADO, "x", 401))
        assertTrue(r.mensaje().contains("credenciales"))
    }

    @Test
    fun `otros errores muestran el detalle del servidor`() {
        val r = ResultadoSincronizacion(error = ResultadoApi.Error(TipoErrorApi.ERROR_SERVIDOR, "Base caída", 500))
        assertTrue(r.mensaje().contains("Base caída"))
    }

    @Test
    fun `una sincronizacion parcial cuenta los problemas`() {
        val r = ResultadoSincronizacion(trasladosEnviados = 1, trasladosConError = 2, registrosRechazados = 1)
        assertFalse(r.completa)
        assertTrue(r.mensaje().contains("3 registro(s) con problemas"))
    }
}
