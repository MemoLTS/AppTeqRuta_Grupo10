package com.example.teqruta.data

import com.example.teqruta.model.Ubicacion
import com.example.teqruta.model.TipoUbicacion
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import io.mockk.verifyOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

// La base de datos (Persistencia) y la cola se reemplazan por mocks de MockK para verificar
// qué le pide el repositorio a la base: qué guarda, qué elimina y qué anota para el servidor.
class RepositorioMockkTest {

    private val bd = mockk<Persistencia>(relaxed = true).also {
        every { it.leerUsuarios() } returns DatosIniciales.usuarios()
        every { it.leerVehiculos() } returns DatosIniciales.vehiculos()
        every { it.leerUbicaciones() } returns DatosIniciales.ubicaciones()
        every { it.leerTramos() } returns DatosIniciales.tramos()
        every { it.leerTraslados() } returns emptyList()
    }
    private val cola = mockk<ColaEliminaciones>(relaxed = true)
    private val repo = RepositorioDatos(bd, cola)

    @Test
    fun `al crearse lee todas las tablas de la base una vez`() {
        verify(exactly = 1) { bd.leerUsuarios() }
        verify(exactly = 1) { bd.leerVehiculos() }
        verify(exactly = 1) { bd.leerUbicaciones() }
        verify(exactly = 1) { bd.leerTramos() }
        verify(exactly = 1) { bd.leerTraslados() }
        assertEquals(DatosIniciales.usuarios().size, repo.usuarios.value.size)
    }

    @Test
    fun `guardar una ubicacion nueva le asigna el siguiente id y la escribe en la base`() {
        val maxId = DatosIniciales.ubicaciones().maxOf { it.id }
        val guardada = repo.guardarUbicacion(Ubicacion(0, "Bodega Nueva", "Talca", "Calle 1 123", TipoUbicacion.CLIENTE))
        assertEquals(maxId + 1, guardada.id)
        verify(exactly = 1) { bd.guardarUbicacion(guardada) }
        assertTrue(repo.ubicaciones.value.any { it.id == guardada.id })
    }

    @Test
    fun `eliminar un tramo lo borra de la base y lo anota en la cola`() {
        val id = DatosIniciales.tramos().first().id
        assertNull(repo.eliminarTramo(id))
        verifyOrder {
            bd.eliminarTramo(id)
            cola.agregar("tramo:$id")
        }
        assertTrue(repo.tramos.value.none { it.id == id })
    }

    @Test
    fun `eliminar un tramo inexistente no toca la base ni la cola`() {
        assertNotNull(repo.eliminarTramo(9_999))
        verify(exactly = 0) { bd.eliminarTramo(any()) }
        verify(exactly = 0) { cola.agregar(any()) }
    }

    @Test
    fun `no elimina una ubicacion en uso por un tramo`() {
        val origen = DatosIniciales.tramos().first().origenId
        assertNotNull(repo.eliminarUbicacion(origen))
        verify(exactly = 0) { bd.eliminarUbicacion(any()) }
    }

    @Test
    fun `eliminacionesPendientes y eliminacionResuelta delegan en la cola`() {
        every { cola.pendientes() } returns setOf("tramo:1")
        assertEquals(setOf("tramo:1"), repo.eliminacionesPendientes())
        repo.eliminacionResuelta("tramo:1")
        verify(exactly = 1) { cola.quitar("tramo:1") }
    }
}
