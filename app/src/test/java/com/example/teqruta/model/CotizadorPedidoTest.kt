package com.example.teqruta.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class CotizadorPedidoTest {
    private val camion = Vehiculo(
        1, 4, "ABCD12", "Camión", TipoVehiculo.EMPRESA,
        costoCombustiblePorKmClp = 100.0, costoTransportePorKmClp = 250.0,
        costoExtraPorKgClp = 12.0, ultimoUsuarioId = 5
    )

    @Test
    fun `cotiza solo kilometraje con el costo de combustible del vehiculo`() {
        val c = CotizadorPedido.cotizar(camion, 50.0)
        assertEquals(5000, c.costoCombustibleClp)
        assertEquals(0, c.costoPesoClp)
        assertEquals(5000, c.totalClp)
    }

    @Test
    fun `suma el recargo por peso`() {
        val c = CotizadorPedido.cotizar(camion, 50.0, 100.0)
        assertEquals(1200, c.costoPesoClp)
        assertEquals(6200, c.totalClp)
    }

    @Test
    fun `redondea decimales a pesos enteros`() {
        val v = camion.copy(costoCombustiblePorKmClp = 87.5)
        assertEquals(1094, CotizadorPedido.cotizar(v, 12.5).totalClp)
    }

    @Test
    fun `un vehiculo sin extra por peso no cobra recargo`() {
        val v = camion.copy(costoExtraPorKgClp = 0.0)
        assertEquals(5000, CotizadorPedido.cotizar(v, 50.0, 900.0).totalClp)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `kilometraje cero es invalido`() { CotizadorPedido.cotizar(camion, 0.0) }

    @Test(expected = IllegalArgumentException::class)
    fun `peso negativo es invalido`() { CotizadorPedido.cotizar(camion, 10.0, -1.0) }

    @Test
    fun `valida kilometraje`() {
        assertNotNull(CotizadorPedido.validarKilometros(""))
        assertNotNull(CotizadorPedido.validarKilometros("0"))
        assertNotNull(CotizadorPedido.validarKilometros("abc"))
        assertNotNull(CotizadorPedido.validarKilometros("5001"))
        assertNull(CotizadorPedido.validarKilometros("12,5"))
    }

    @Test
    fun `el peso es opcional pero no puede ser negativo ni exceder el maximo`() {
        assertNull(CotizadorPedido.validarPeso(""))
        assertNull(CotizadorPedido.validarPeso("250"))
        assertNotNull(CotizadorPedido.validarPeso("-3"))
        assertNotNull(CotizadorPedido.validarPeso("100001"))
        assertNotNull(CotizadorPedido.validarPeso("x"))
    }

    @Test
    fun `el pago al conductor ingresado es aparte y se suma al total`() {
        val c = CotizadorPedido.cotizar(camion, 50.0, 100.0, pagoConductorClp = 2000)
        assertEquals(2000, c.pagoConductorClp)
        assertEquals(6200, c.subtotalClp)        // 5.000 + 1.200
        assertEquals(8200, c.totalClp)
    }

    @Test
    fun `sin pago ingresado el conductor no suma`() {
        val c = CotizadorPedido.cotizar(camion, 50.0)
        assertEquals(0, c.pagoConductorClp)
        assertEquals(c.subtotalClp, c.totalClp)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `pago al conductor negativo es invalido`() { CotizadorPedido.cotizar(camion, 10.0, 0.0, -5) }

    @Test
    fun `valida el pago al conductor del formulario`() {
        assertNull(CotizadorPedido.validarPagoConductor(""))
        assertNull(CotizadorPedido.validarPagoConductor("25000"))
        assertNotNull(CotizadorPedido.validarPagoConductor("-1"))
        assertNotNull(CotizadorPedido.validarPagoConductor("abc"))
        assertNotNull(CotizadorPedido.validarPagoConductor("10000001"))
    }
}
