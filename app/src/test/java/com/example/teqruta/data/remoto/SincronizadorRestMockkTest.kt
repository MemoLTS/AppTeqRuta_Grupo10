package com.example.teqruta.data.remoto

import com.example.teqruta.data.persistenciaDePrueba
import com.example.teqruta.data.repositorioDePrueba
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

// ApiTeqRuta y AlmacenSync son mocks de MockK: se verifica con qué datos y en qué orden habla el sincronizador con el servidor.
class SincronizadorRestMockkTest {

    private val api = mockk<ApiTeqRuta>().also {
        coEvery { it.enviarUsuario(any()) } returns ResultadoApi.Exito(Unit)
        coEvery { it.enviarVehiculo(any()) } returns ResultadoApi.Exito(Unit)
        coEvery { it.enviarUbicacion(any()) } returns ResultadoApi.Exito(Unit)
        coEvery { it.enviarTramo(any()) } returns ResultadoApi.Exito(Unit)
        coEvery { it.enviarTraslado(any()) } returns ResultadoApi.Exito(Unit)
        coEvery { it.eliminarVehiculo(any()) } returns ResultadoApi.Exito(Unit)
        coEvery { it.eliminarUbicacion(any()) } returns ResultadoApi.Exito(Unit)
        coEvery { it.eliminarTramo(any()) } returns ResultadoApi.Exito(Unit)
        coEvery { it.obtenerUsuarios() } returns ResultadoApi.Exito(emptyList())
        coEvery { it.obtenerUbicaciones() } returns ResultadoApi.Exito(emptyList())
        coEvery { it.obtenerVehiculos() } returns ResultadoApi.Exito(emptyList())
        coEvery { it.obtenerTramos() } returns ResultadoApi.Exito(emptyList())
    }
    private val almacen = mockk<AlmacenSync>(relaxed = true).also {
        io.mockk.every { it.enviados() } returns emptySet()
    }
    private val repo = repositorioDePrueba(persistenciaDePrueba())
    private val sincronizador = SincronizadorRest(api, repo, almacen, reloj = { 123L })

    @Test
    fun `envia cada usuario, vehiculo, ubicacion y tramo local una vez`() = runBlocking {
        val r = sincronizador.sincronizar()
        coVerify(exactly = repo.usuarios.value.size) { api.enviarUsuario(any()) }
        coVerify(exactly = repo.vehiculos.value.size) { api.enviarVehiculo(any()) }
        coVerify(exactly = repo.ubicaciones.value.size) { api.enviarUbicacion(any()) }
        coVerify(exactly = repo.tramos.value.size) { api.enviarTramo(any()) }
        assertTrue(r.completa)
    }

    @Test
    fun `guarda la hora de la ultima sincronizacion cuando termina bien`() = runBlocking {
        sincronizador.sincronizar()
        verify(exactly = 1) { almacen.guardarUltimaSincronizacion(123L) }
    }

    @Test
    fun `si no hay conexion al enviar usuarios no sigue y no guarda la hora`() = runBlocking {
        coEvery { api.enviarUsuario(any()) } returns ResultadoApi.Error(TipoErrorApi.SIN_CONEXION, "sin red")
        val r = sincronizador.sincronizar()
        assertEquals(TipoErrorApi.SIN_CONEXION, r.error!!.tipo)
        coVerify(exactly = 0) { api.enviarVehiculo(any()) }
        coVerify(exactly = 0) { api.obtenerUsuarios() }
        verify(exactly = 0) { almacen.guardarUltimaSincronizacion(any()) }
    }

    @Test
    fun `una eliminacion pendiente llama al DELETE correcto`() = runBlocking {
        val id = repo.tramos.value.first().id
        repo.eliminarTramo(id)
        sincronizador.sincronizar()
        coVerify(exactly = 1) { api.eliminarTramo(id) }
        coVerify(exactly = 0) { api.eliminarVehiculo(any()) }
    }
}
