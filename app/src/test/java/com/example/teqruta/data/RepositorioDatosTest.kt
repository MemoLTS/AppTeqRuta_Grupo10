package com.example.teqruta.data

import com.example.teqruta.model.EstadoTraslado
import com.example.teqruta.model.TipoVehiculo
import com.example.teqruta.model.Vehiculo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RepositorioDatosTest {

    // Datos de ejemplo: sede (1) → Chillán (3) son 112 km con 3.200 de peaje; la camioneta BCDF12 cuesta 150 por km
    private val repo = repositorioDePrueba()

    @Test
    fun `iniciar un traslado asigna id y guarda la patente en mayusculas`() {
        val t = repo.iniciarTraslado(4, "bcdf12", 1, 3, ahoraMs = 1_000)
        assertEquals(1, t.id)
        assertEquals("BCDF12", t.patente)
        assertEquals(EstadoTraslado.EN_CURSO, t.estado)
        assertEquals(t, repo.trasladoEnCurso(4))
    }

    @Test
    fun `los ids de los traslados son consecutivos`() {
        val a = repo.iniciarTraslado(4, "BCDF12", 1, 3, 1_000)
        val b = repo.iniciarTraslado(4, "BCDF12", 3, 1, 2_000)
        assertEquals(listOf(1, 2), listOf(a.id, b.id))
    }

    @Test
    fun `finalizar calcula el costo con datos oficiales y deja el traslado por validar`() {
        val t = repo.iniciarTraslado(4, "BCDF12", 1, 3, 1_000)
        val fin = repo.finalizarTraslado(t.id, distanciaKm = 112.0, gastoVehiculoClp = null, ahoraMs = 5_000)!!
        assertEquals(EstadoTraslado.PENDIENTE_VALIDACION, fin.estado)
        // 112 km * 150 = 16.800 + 3.200 de peaje
        assertEquals(20_000, fin.calculo!!.costoTotalClp)
        assertFalse(fin.hayDesviacion)
        assertEquals(5_000L, fin.finMs)
        assertNull(repo.trasladoEnCurso(4))
    }

    @Test
    fun `finalizar con km distintos marca desviacion sin cambiar el monto`() {
        val t = repo.iniciarTraslado(4, "BCDF12", 1, 3, 1_000)
        val fin = repo.finalizarTraslado(t.id, 125.0, 8_000, 5_000)!!
        assertTrue(fin.hayDesviacion)
        assertEquals(20_000, fin.calculo!!.costoTotalClp)
        // el gasto declarado se guarda aparte y no altera el monto
        assertEquals(8_000, fin.gastoVehiculoClp)
    }

    @Test
    fun `finalizar un traslado sin tramo oficial retorna null`() {
        // no existe tramo entre las ubicaciones 4 y 5
        val t = repo.iniciarTraslado(4, "BCDF12", 4, 5, 1_000)
        assertNull(repo.finalizarTraslado(t.id, 100.0, null, 2_000))
        assertEquals(EstadoTraslado.EN_CURSO, repo.traslados.value.single().estado)
    }

    @Test
    fun `finalizar un traslado que no existe retorna null`() {
        assertNull(repo.finalizarTraslado(99, 10.0, null, 0))
    }

    @Test
    fun `el tramo se encuentra en cualquier sentido`() {
        assertNotNull(repo.tramoEntre(1, 3))
        assertNotNull(repo.tramoEntre(3, 1))
        assertNull(repo.tramoEntre(4, 5))
    }

    @Test
    fun `un tramo desactivado se ignora salvo que se pida incluirlo`() {
        val tramo = repo.tramoEntre(1, 3)!!
        repo.guardarTramo(tramo.copy(activo = false))
        assertNull(repo.tramoEntre(1, 3))
        assertNotNull(repo.tramoEntre(1, 3, soloActivos = false))
    }

    @Test
    fun `resolver un traslado lo valida o lo rechaza con motivo`() {
        val t = repo.iniciarTraslado(4, "BCDF12", 1, 3, 1_000)
        repo.finalizarTraslado(t.id, 112.0, null, 2_000)

        val validado = repo.resolverTraslado(t.id, true, jefeId = 2, motivo = null, ahoraMs = 3_000)!!
        assertEquals(EstadoTraslado.VALIDADO, validado.estado)
        assertEquals(2, validado.validadoPorId)

        val rechazado = repo.resolverTraslado(t.id, false, 2, "Km no coinciden", 4_000)!!
        assertEquals(EstadoTraslado.RECHAZADO, rechazado.estado)
        assertEquals("Km no coinciden", rechazado.motivoRechazo)
    }

    @Test
    fun `la patente se busca sin distinguir mayusculas`() {
        assertEquals("BCDF12", repo.vehiculoPorPatente("bcdf12")?.patente)
        assertNull(repo.vehiculoPorPatente("ZZZZ99"))
    }

    @Test
    fun `guardar con id 0 crea y con id existente reemplaza`() {
        val nuevo = repo.guardarVehiculo(Vehiculo(0, 4, "WXYZ12", "Nuevo", TipoVehiculo.EMPRESA, 60.0, 90.0))
        assertEquals(4, nuevo.id)
        repo.guardarVehiculo(nuevo.copy(costoTransportePorKmClp = 95.0))
        assertEquals(4, repo.vehiculos.value.size)
        assertEquals(95.0, repo.vehiculos.value.first { it.id == 4 }.costoTransportePorKmClp, 0.0)
    }

    @Test
    fun `propone el ultimo destino y la ultima patente del tecnico`() {
        assertNull(repo.ultimoDestinoDe(4))
        repo.iniciarTraslado(4, "BCDF12", 1, 3, 1_000)
        repo.iniciarTraslado(4, "GHJK34", 3, 4, 9_000)
        assertEquals(4, repo.ultimoDestinoDe(4))
        assertEquals("GHJK34", repo.ultimaPatenteDe(4))
    }

    @Test
    fun `el ultimo destino ignora los traslados rechazados`() {
        val t = repo.iniciarTraslado(4, "BCDF12", 1, 3, 1_000)
        repo.finalizarTraslado(t.id, 112.0, null, 2_000)
        repo.resolverTraslado(t.id, false, 2, "Motivo de prueba", 3_000)
        assertNull(repo.ultimoDestinoDe(4))
    }
}
