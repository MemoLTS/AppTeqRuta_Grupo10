package com.example.teqruta.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModeloTest {

    private val tramo = Tramo(1, origenId = 1, destinoId = 3, distanciaKm = 112.0, peajeClp = 3_200)

    @Test
    fun `un tramo vale en ambos sentidos`() {
        assertTrue(tramo.conecta(1, 3))
        assertTrue(tramo.conecta(3, 1))
        assertFalse(tramo.conecta(1, 2))
        assertFalse(tramo.conecta(2, 3))
    }

    @Test
    fun `un traslado nuevo esta en curso y sin desviacion`() {
        val t = Traslado(1, 4, "BCDF12", 1, 3, inicioMs = 0)
        assertEquals(EstadoTraslado.EN_CURSO, t.estado)
        assertFalse(t.hayDesviacion)
    }

    @Test
    fun `un traslado refleja la desviacion de su calculo`() {
        val vehiculo = Vehiculo(1, 4, "BCDF12", "Camión", TipoVehiculo.EMPRESA, 90.0, 150.0)
        val calculo = CalculadoraCostos.calcular(tramo, vehiculo, 125.0, 0)
        assertTrue(Traslado(1, 4, "BCDF12", 1, 3, 0, calculo = calculo).hayDesviacion)
    }

    @Test
    fun `el ejemplo del caso Concepcion Chillan cuesta 20000 pesos`() {
        val vehiculo = Vehiculo(1, 4, "BCDF12", "Camión", TipoVehiculo.EMPRESA, 90.0, 150.0)
        val c = CalculadoraCostos.calcular(tramo, vehiculo, 112.0, 0)
        assertEquals(16_800, c.costoDistanciaClp)
        assertEquals(20_000, c.costoTotalClp)
        assertEquals(0.0, c.desviacionPct, 0.0)
    }

    @Test
    fun `el vehiculo apunta a su usuario por id y calcula su margen por km`() {
        val v = Vehiculo(1, usuarioId = 4, patente = "BCDF12", descripcion = "Camión", tipo = TipoVehiculo.EMPRESA,
            costoCombustiblePorKmClp = 90.0, costoTransportePorKmClp = 150.0)
        assertEquals(4, v.usuarioId)
        assertEquals(60.0, v.margenPorKmClp, 0.0)
    }

    @Test
    fun `el costo del traslado usa el transporte por km y no el combustible`() {
        val v = Vehiculo(1, 4, "BCDF12", "Camión", TipoVehiculo.EMPRESA, 90.0, 150.0)
        val c = CalculadoraCostos.calcular(tramo, v, 112.0, 0)
        assertEquals(150.0, c.costoPorKmClp, 0.0)
        // 112 km * 150 (transporte) = 16.800; con el combustible habrían sido 10.080
        assertEquals(16_800, c.costoDistanciaClp)
    }

    @Test
    fun `cada rol tiene permisos y ninguno puede todo`() {
        Rol.values().forEach { assertTrue(it.permisos.isNotEmpty()) }
        Rol.values().forEach { assertTrue(it.permisos.size < Permiso.values().size) }
    }

    @Test
    fun `el tecnico no puede ver costos ni validar`() {
        assertFalse(Permiso.VER_COSTOS_DETALLE in Rol.TECNICO.permisos)
        assertFalse(Permiso.VALIDAR_TRASLADOS in Rol.TECNICO.permisos)
    }

    @Test
    fun `gerencia es solo lectura`() {
        val p = Rol.GERENCIA_FINANZAS.permisos
        assertFalse(Permiso.VALIDAR_TRASLADOS in p)
        assertFalse(Permiso.REGISTRAR_TRASLADOS in p)
        assertFalse(Permiso.GESTIONAR_CATALOGOS in p)
    }

    @Test fun `el conductor registra y ve solo sus traslados y cuenta como usuario operativo`() {
        assertTrue(Rol.CONDUCTOR.esOperativo)
        assertTrue(Rol.TECNICO.esOperativo)
        assertFalse(Rol.JEFE_SERVICIO.esOperativo)
        assertTrue(Permiso.REGISTRAR_TRASLADOS in Rol.CONDUCTOR.permisos)
        assertFalse(Permiso.VALIDAR_TRASLADOS in Rol.CONDUCTOR.permisos)
    }
}
