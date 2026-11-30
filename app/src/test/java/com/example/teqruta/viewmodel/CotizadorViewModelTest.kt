package com.example.teqruta.viewmodel

import com.example.teqruta.data.RepositorioDatos
import com.example.teqruta.data.persistenciaDePrueba
import com.example.teqruta.model.Rol
import com.example.teqruta.model.Usuario
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CotizadorViewModelTest {
    private val admin = Usuario(1, "Admin", "a@teqruta.cl", Rol.ADMINISTRADOR, true, "", "")
    private val repo = RepositorioDatos(persistenciaDePrueba())
    private val vm = CotizadorViewModel(repo)

    @Test
    fun `cotiza con vehiculo y kilometraje`() {
        val v = vm.vehiculosDisponibles(admin).first()
        vm.onVehiculoChange(v.id)
        vm.onKilometrosChange("40")
        assertTrue(vm.cotizar(admin))
        val esperado = Math.round(40 * v.costoCombustiblePorKmClp).toInt()
        assertEquals(esperado, vm.estado.value.cotizacion!!.totalClp)
    }

    @Test
    fun `sin vehiculo ni kilometraje muestra errores y no cotiza`() {
        assertFalse(vm.cotizar(admin))
        assertNotNull(vm.estado.value.errores["vehiculo"])
        assertNotNull(vm.estado.value.errores["kilometros"])
        assertNull(vm.estado.value.cotizacion)
    }

    @Test
    fun `cambiar un dato descarta la cotizacion anterior`() {
        vm.onVehiculoChange(vm.vehiculosDisponibles(admin).first().id)
        vm.onKilometrosChange("10")
        vm.cotizar(admin)
        vm.onKilometrosChange("20")
        assertNull(vm.estado.value.cotizacion)
    }

    @Test
    fun `un conductor solo cotiza con los vehiculos que tiene asignados`() {
        val conductor = Usuario(8, "Conductor Uno", "c1@teqruta.cl", Rol.CONDUCTOR, true, "", "", jefeId = 2)
        val propios = vm.vehiculosDisponibles(conductor)
        assertTrue(propios.isNotEmpty())
        assertTrue(propios.all { it.usuarioId == 8 })
        assertTrue(vm.vehiculosDisponibles(admin).size > propios.size)
    }

    @Test
    fun `limpiar reinicia el formulario`() {
        vm.onKilometrosChange("5")
        vm.limpiar()
        assertEquals("", vm.estado.value.kilometros)
    }

    @Test
    fun `el pago al conductor ingresado se muestra aparte y se suma`() {
        val v = vm.vehiculosDisponibles(admin).first()
        vm.onVehiculoChange(v.id)
        vm.onKilometrosChange("40")
        vm.onPagoConductorChange("30000")
        assertTrue(vm.cotizar(admin))
        val c = vm.estado.value.cotizacion!!
        assertEquals(30_000, c.pagoConductorClp)
        assertEquals(c.subtotalClp + 30_000, c.totalClp)
    }

    @Test
    fun `un pago al conductor invalido impide cotizar`() {
        vm.onVehiculoChange(vm.vehiculosDisponibles(admin).first().id)
        vm.onKilometrosChange("40")
        vm.onPagoConductorChange("-5")
        assertFalse(vm.cotizar(admin))
        assertNotNull(vm.estado.value.errores["pagoConductor"])
    }
}
