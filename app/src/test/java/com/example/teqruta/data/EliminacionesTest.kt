package com.example.teqruta.data

import com.example.teqruta.model.EstadoTraslado
import com.example.teqruta.model.TipoUbicacion
import com.example.teqruta.model.Ubicacion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

// Eliminar vehículos, ubicaciones y tramos: reglas de uso y cola de eliminaciones pendientes.
class EliminacionesTest {

    private val persistencia = persistenciaDePrueba()
    private val cola = ColaEliminacionesMemoria()
    private val repo = RepositorioDatos(persistencia, cola)

    @Test
    fun `elimina un tramo, lo saca de la base y lo anota en la cola`() {
        val id = repo.tramos.value.first().id
        assertNull(repo.eliminarTramo(id))
        assertTrue(repo.tramos.value.none { it.id == id })
        assertTrue(persistencia.leerTramos().none { it.id == id })
        assertEquals(setOf("tramo:$id"), cola.pendientes())
    }

    @Test
    fun `eliminar un tramo que no existe informa y no anota nada`() {
        assertNotNull(repo.eliminarTramo(9999))
        assertTrue(cola.pendientes().isEmpty())
    }

    @Test
    fun `elimina una ubicacion que nadie usa`() {
        val nueva = repo.guardarUbicacion(Ubicacion(90, "Bodega Norte", "Rancagua", "Calle 123", TipoUbicacion.CLIENTE, true))
        assertNull(repo.eliminarUbicacion(nueva.id))
        assertTrue(repo.ubicaciones.value.none { it.id == nueva.id })
        assertTrue("ubicacion:${nueva.id}" in cola.pendientes())
    }

    @Test
    fun `no elimina una ubicacion usada por un tramo`() {
        val tramo = repo.tramos.value.first()
        val motivo = repo.eliminarUbicacion(tramo.origenId)
        assertNotNull(motivo)
        assertTrue(repo.ubicaciones.value.any { it.id == tramo.origenId })
        assertTrue(cola.pendientes().isEmpty())
    }

    @Test
    fun `no elimina un vehiculo con traslados pero si uno sin traslados`() {
        val t = repo.iniciarTraslado(4, "BCDF12", 1, 3, 1_000)
        repo.finalizarTraslado(t.id, 112.0, null, 2_000)
        assertEquals(EstadoTraslado.PENDIENTE_VALIDACION, repo.traslados.value.single().estado)

        val conTraslados = repo.vehiculoPorPatente("BCDF12")!!
        assertNotNull(repo.eliminarVehiculo(conTraslados.id))
        assertNotNull(repo.vehiculoPorPatente("BCDF12"))

        val libre = repo.vehiculos.value.first { it.patente != "BCDF12" }
        assertNull(repo.eliminarVehiculo(libre.id))
        assertTrue("vehiculo:${libre.id}" in cola.pendientes())
    }

    @Test
    fun `eliminacionResuelta quita la clave de la cola`() {
        val id = repo.tramos.value.first().id
        repo.eliminarTramo(id)
        repo.eliminacionResuelta("tramo:$id")
        assertTrue(repo.eliminacionesPendientes().isEmpty())
    }

    @Test
    fun `la cola en memoria no repite claves y permite quitar`() {
        val c = ColaEliminacionesMemoria()
        c.agregar("tramo:1"); c.agregar("tramo:1"); c.agregar("vehiculo:2")
        assertEquals(setOf("tramo:1", "vehiculo:2"), c.pendientes())
        c.quitar("tramo:1")
        assertEquals(setOf("vehiculo:2"), c.pendientes())
    }
}
