package com.example.teqruta.viewmodel

import com.example.teqruta.data.RepositorioDatos
import com.example.teqruta.data.persistenciaDePrueba
import com.example.teqruta.model.Rol
import com.example.teqruta.model.Usuario
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogoEliminarTest {
    private val admin = Usuario(1, "Admin", "a@teqruta.cl", Rol.ADMINISTRADOR, true, "", "")
    private val tecnico = Usuario(4, "Tecnico", "t@teqruta.cl", Rol.TECNICO, true, "", "")
    private val repo = RepositorioDatos(persistenciaDePrueba())
    private val vm = CatalogoViewModel(repo, reloj = { 0L })

    @Test
    fun `el administrador elimina un tramo y no queda aviso`() {
        val id = vm.tramos.value.first().id
        vm.eliminarTramo(admin, id)
        assertNull(vm.aviso.value)
        assertTrue(vm.tramos.value.none { it.id == id })
        assertEquals(1, repo.eliminacionesPendientes().size)
    }

    @Test
    fun `un tecnico no puede eliminar`() {
        val id = vm.tramos.value.first().id
        vm.eliminarTramo(tecnico, id)
        assertTrue(vm.tramos.value.any { it.id == id })
        assertTrue(repo.eliminacionesPendientes().isEmpty())
    }

    @Test
    fun `eliminar una ubicacion en uso deja un aviso que se puede cerrar`() {
        val id = vm.tramos.value.first().origenId
        vm.eliminarUbicacion(admin, id)
        assertNotNull(vm.aviso.value)
        assertTrue(vm.ubicaciones.value.any { it.id == id })
        vm.cerrarAviso()
        assertNull(vm.aviso.value)
    }

    @Test
    fun `eliminar un vehiculo sin traslados funciona`() {
        val id = vm.vehiculos.value.first().id
        vm.eliminarVehiculo(admin, id)
        assertNull(vm.aviso.value)
        assertTrue(vm.vehiculos.value.none { it.id == id })
    }
}
