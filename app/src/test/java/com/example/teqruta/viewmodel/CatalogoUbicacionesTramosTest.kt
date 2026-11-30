package com.example.teqruta.viewmodel

import com.example.teqruta.data.DatosIniciales
import com.example.teqruta.data.PersistenciaEnMemoria
import com.example.teqruta.data.RepositorioDatos
import com.example.teqruta.model.Rol
import com.example.teqruta.model.TipoUbicacion
import com.example.teqruta.model.Usuario
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

// Formularios de ubicaciones y tramos del administrador (los de vehículos están en CatalogoViewModelTest).
class CatalogoUbicacionesTramosTest {

    private val admin = Usuario(1, "Admin", "a@teqruta.cl", Rol.ADMINISTRADOR, true, "", "")
    private val tecnico = Usuario(4, "Tec", "t@teqruta.cl", Rol.TECNICO, true, "", "", jefeId = 2)

    private val repo = RepositorioDatos(
        PersistenciaEnMemoria(
            usuarios = listOf(admin, tecnico),
            vehiculos = DatosIniciales.vehiculos(),
            ubicaciones = DatosIniciales.ubicaciones(),
            tramos = DatosIniciales.tramos()
        )
    )
    private val vm = CatalogoViewModel(repo, reloj = { 0L })

    // ---------- Ubicaciones ----------

    private fun llenarUbicacion(nombre: String = "Bodega Nueva", ciudad: String = "Osorno", direccion: String = "Calle 123") {
        vm.nuevaUbicacion(admin)
        vm.cambiarUbicacion("nombre") { it.copy(nombre = nombre) }
        vm.cambiarUbicacion("ciudad") { it.copy(ciudad = ciudad) }
        vm.cambiarUbicacion("direccion") { it.copy(direccion = direccion) }
    }

    @Test fun `solo el administrador abre el formulario de ubicacion`() {
        vm.nuevaUbicacion(tecnico)
        assertNull(vm.ubicacionForm.value)
        vm.nuevaUbicacion(admin)
        assertNotNull(vm.ubicacionForm.value)
    }

    @Test fun `guarda una ubicacion nueva con los textos recortados`() {
        llenarUbicacion(nombre = "  Bodega Nueva ", ciudad = " Osorno ", direccion = " Calle 123 ")
        assertTrue(vm.guardarUbicacion(admin))
        val u = repo.ubicaciones.value.last()
        assertEquals(Triple("Bodega Nueva", "Osorno", "Calle 123"), Triple(u.nombre, u.ciudad, u.direccion))
        assertEquals(6, repo.ubicaciones.value.size)
        assertNull(vm.ubicacionForm.value)
    }

    @Test fun `un tecnico no puede guardar una ubicacion`() {
        llenarUbicacion()
        assertFalse(vm.guardarUbicacion(tecnico))
        assertEquals(5, repo.ubicaciones.value.size)
    }

    @Test fun `guardar sin formulario abierto no hace nada`() = assertFalse(vm.guardarUbicacion(admin))

    @Test fun `ubicacion vacia marca nombre, ciudad y direccion`() {
        vm.nuevaUbicacion(admin)
        assertFalse(vm.guardarUbicacion(admin))
        assertEquals(setOf("nombre", "ciudad", "direccion"), vm.ubicacionForm.value!!.errores.keys)
    }

    @Test fun `nombre demasiado corto o direccion corta se rechazan`() {
        llenarUbicacion(nombre = "ab", direccion = "x")
        assertFalse(vm.guardarUbicacion(admin))
        assertEquals(setOf("nombre", "direccion"), vm.ubicacionForm.value!!.errores.keys)
    }

    @Test fun `nombre repetido se rechaza sin distinguir mayusculas`() {
        llenarUbicacion(nombre = "CENTRO DE DISTRIBUCIÓN CONCEPCIÓN")
        assertFalse(vm.guardarUbicacion(admin))
        assertTrue(vm.ubicacionForm.value!!.errores["nombre"]!!.contains("Ya existe"))
    }

    @Test fun `editar una ubicacion conserva su propio nombre`() {
        vm.editarUbicacion(admin, 2)
        assertEquals("Bodega Cliente Concepción", vm.ubicacionForm.value!!.nombre)
        vm.cambiarUbicacion("ciudad") { it.copy(ciudad = "San Pedro") }
        assertTrue(vm.guardarUbicacion(admin))
        assertEquals("San Pedro", repo.ubicaciones.value.first { it.id == 2 }.ciudad)
        assertEquals(5, repo.ubicaciones.value.size)
    }

    @Test fun `se puede desactivar una ubicacion y cambiar su tipo`() {
        vm.editarUbicacion(admin, 4)
        vm.cambiarUbicacion("activa") { it.copy(activa = false, tipo = TipoUbicacion.SEDE) }
        vm.guardarUbicacion(admin)
        val u = repo.ubicaciones.value.first { it.id == 4 }
        assertFalse(u.activa)
        assertEquals(TipoUbicacion.SEDE, u.tipo)
    }

    @Test fun `editar una ubicacion inexistente no abre el formulario`() {
        vm.editarUbicacion(admin, 999)
        assertNull(vm.ubicacionForm.value)
    }

    @Test fun `cambiar un campo borra su error y cerrar descarta el formulario`() {
        vm.nuevaUbicacion(admin)
        vm.guardarUbicacion(admin)
        vm.cambiarUbicacion("nombre") { it.copy(nombre = "Algo") }
        assertFalse("nombre" in vm.ubicacionForm.value!!.errores)
        vm.cerrarUbicacion()
        assertNull(vm.ubicacionForm.value)
    }

    // ---------- Tramos ----------

    private fun llenarTramo(origen: Int? = 2, destino: Int? = 4, distancia: String = "95,5", peaje: String = "1500") {
        vm.nuevoTramo(admin)
        vm.cambiarTramo("origen") { it.copy(origenId = origen) }
        vm.cambiarTramo("destino") { it.copy(destinoId = destino) }
        vm.cambiarTramo("distancia") { it.copy(distanciaKm = distancia) }
        vm.cambiarTramo("peaje") { it.copy(peajeClp = peaje) }
    }

    @Test fun `guarda un tramo nuevo con decimales`() {
        llenarTramo()
        assertTrue(vm.guardarTramo(admin))
        val t = repo.tramos.value.last()
        assertEquals(Triple(2, 4, 95.5), Triple(t.origenId, t.destinoId, t.distanciaKm))
        assertEquals(1500, t.peajeClp)
        assertEquals(7, repo.tramos.value.size)
        assertNull(vm.tramoForm.value)
    }

    @Test fun `el tramo nuevo queda disponible en ambos sentidos`() {
        llenarTramo()
        vm.guardarTramo(admin)
        assertNotNull(repo.tramoEntre(4, 2))
    }

    @Test fun `un tecnico no puede guardar un tramo`() {
        llenarTramo()
        assertFalse(vm.guardarTramo(tecnico))
    }

    @Test fun `tramo sin origen ni destino se rechaza`() {
        llenarTramo(origen = null, destino = null)
        assertFalse(vm.guardarTramo(admin))
        assertTrue(vm.tramoForm.value!!.errores.keys.containsAll(listOf("origen", "destino")))
    }

    @Test fun `origen igual al destino se rechaza`() {
        llenarTramo(origen = 2, destino = 2)
        assertFalse(vm.guardarTramo(admin))
        assertTrue(vm.tramoForm.value!!.errores["destino"]!!.contains("distinto"))
    }

    @Test fun `ya existe un tramo entre esas ubicaciones en cualquier sentido`() {
        llenarTramo(origen = 3, destino = 1)  // existe 1→3
        assertFalse(vm.guardarTramo(admin))
        assertTrue(vm.tramoForm.value!!.errores["destino"]!!.contains("Ya existe"))
    }

    @Test fun `distancia invalida se rechaza`() {
        for (mala in listOf("", "abc", "0", "-3", "1501")) {
            llenarTramo(distancia = mala)
            assertFalse(mala, vm.guardarTramo(admin))
            assertNotNull(mala, vm.tramoForm.value!!.errores["distancia"])
        }
    }

    @Test fun `peaje invalido se rechaza`() {
        for (malo in listOf("", "x", "-1", "200001", "10,5")) {
            llenarTramo(peaje = malo)
            assertFalse(malo, vm.guardarTramo(admin))
            assertNotNull(malo, vm.tramoForm.value!!.errores["peaje"])
        }
    }

    @Test fun `peaje cero es valido`() {
        llenarTramo(peaje = "0")
        assertTrue(vm.guardarTramo(admin))
    }

    @Test fun `editar un tramo carga sus valores y permite cambiarlos`() {
        vm.editarTramo(admin, 2)
        assertEquals("112.0", vm.tramoForm.value!!.distanciaKm)
        vm.cambiarTramo("distancia") { it.copy(distanciaKm = "113") }
        assertTrue(vm.guardarTramo(admin))
        assertEquals(113.0, repo.tramos.value.first { it.id == 2 }.distanciaKm, 0.0)
        assertEquals(6, repo.tramos.value.size)
    }

    @Test fun `editar un tramo inexistente no abre el formulario`() {
        vm.editarTramo(admin, 999)
        assertNull(vm.tramoForm.value)
    }

    @Test fun `cerrarTodo cierra todos los formularios`() {
        vm.nuevoVehiculo(admin); vm.nuevaUbicacion(admin); vm.nuevoTramo(admin)
        vm.cerrarTodo()
        assertNull(vm.vehiculoForm.value); assertNull(vm.ubicacionForm.value); assertNull(vm.tramoForm.value)
    }

    @Test fun `el viewmodel expone los catalogos del repositorio`() {
        assertEquals(3, vm.vehiculos.value.size)
        assertEquals(5, vm.ubicaciones.value.size)
        assertEquals(6, vm.tramos.value.size)
        assertEquals(2, vm.usuarios.value.size)
    }
}
