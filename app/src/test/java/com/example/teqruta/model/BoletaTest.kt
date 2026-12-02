package com.example.teqruta.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BoletaTest {
    private val emisor = Usuario(2, "Jefa Uno", "j@teqruta.cl", Rol.JEFE_SERVICIO, true, "", "")
    private val conductor = Usuario(8, "Conductor Uno", "c@teqruta.cl", Rol.CONDUCTOR, true, "", "")
    private val vehiculo = Vehiculo(1, 8, "BCDF12", "Camión de reparto", TipoVehiculo.EMPRESA, 130.0, 300.0, true, 50.0)
    private val cotizacion = CotizadorPedido.cotizar(vehiculo, 50.0, 100.0, 15_000)

    @Test
    fun `el numero lleva ceros a la izquierda`() {
        assertEquals("B-000001", Boleta.formatearNumero(1))
        assertEquals("B-000123", Boleta.formatearNumero(123))
    }

    @Test
    fun `la boleta copia los montos de la cotizacion`() {
        val b = Boleta.desde(cotizacion, vehiculo, emisor, conductor, 5L)
        assertEquals(cotizacion.totalClp, b.totalClp)
        assertEquals(cotizacion.subtotalClp + 15_000, b.totalClp)
        assertEquals("BCDF12", b.patente)
        assertEquals("Conductor Uno", b.conductorNombre)
        assertEquals("Jefa Uno", b.emisorNombre)
        assertEquals(5L, b.emitidaMs)
    }

    @Test
    fun `el documento contiene los datos principales`() {
        val b = Boleta.desde(cotizacion, vehiculo, emisor, conductor, 0L).copy(id = 7, numero = "B-000007")
        val t = DocumentoBoleta.texto(b)
        assertTrue(t.contains("B-000007"))
        assertTrue(t.contains("BCDF12"))
        assertTrue(t.contains("Conductor Uno"))
        assertTrue(t.contains("TOTAL A PAGAR"))
        assertTrue(t.contains("No es un documento tributario"))
    }

    @Test
    fun `sin conductor el documento lo indica`() {
        val b = Boleta.desde(cotizacion, vehiculo, emisor, null, 0L).copy(numero = "B-000001")
        assertTrue(DocumentoBoleta.texto(b).contains("Sin conductor asignado"))
        assertFalse(DocumentoBoleta.texto(b).contains("Conductor Uno"))
    }
}
