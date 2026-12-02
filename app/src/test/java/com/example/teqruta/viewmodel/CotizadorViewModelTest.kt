package com.example.teqruta.viewmodel

import com.example.teqruta.data.RepositorioDatos
import com.example.teqruta.data.DatosIniciales
import com.example.teqruta.data.PersistenciaEnMemoria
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

    // ---------- Boleta de pago ----------

    private fun cotizarConConductor(): Boolean {
        val repo2 = RepositorioDatos(PersistenciaEnMemoria(
            usuarios = DatosIniciales.usuarios(), vehiculos = DatosIniciales.vehiculos(),
            ubicaciones = DatosIniciales.ubicaciones(), tramos = DatosIniciales.tramos()
        ))
        vmBoleta = CotizadorViewModel(repo2)
        val v = vmBoleta.vehiculosDisponibles(admin).first { it.usuarioId == 8 }
        vmBoleta.onVehiculoChange(v.id)
        vmBoleta.onKilometrosChange("40")
        vmBoleta.onPesoChange("100")
        vmBoleta.onPagoConductorChange("15000")
        return vmBoleta.cotizar(admin)
    }

    private lateinit var vmBoleta: CotizadorViewModel

    @Test
    fun `generar boleta guarda los datos de la cotizacion`() {
        assertTrue(cotizarConConductor())
        val c = vmBoleta.estado.value.cotizacion!!
        val b = vmBoleta.generarBoleta(admin, 1_000L)!!
        assertEquals(1, b.id)
        assertEquals("B-000001", b.numero)
        assertEquals(c.totalClp, b.totalClp)
        assertEquals(15_000, b.pagoConductorClp)
        assertEquals(40.0, b.kilometros, 0.0)
        assertEquals("Conductor Uno", b.conductorNombre)
        assertEquals(admin.id, b.emisorId)
        assertEquals(listOf(b), vmBoleta.boletas.value)
    }

    @Test
    fun `sin cotizacion no se genera boleta`() {
        assertNull(vm.generarBoleta(admin))
        assertTrue(vm.boletas.value.isEmpty())
    }

    @Test
    fun `tocar generar dos veces no duplica la boleta`() {
        cotizarConConductor()
        val a = vmBoleta.generarBoleta(admin)
        val b = vmBoleta.generarBoleta(admin)
        assertEquals(a, b)
        assertEquals(1, vmBoleta.boletas.value.size)
    }

    @Test
    fun `cambiar un dato descarta la boleta y la siguiente tiene otro numero`() {
        cotizarConConductor()
        vmBoleta.generarBoleta(admin)
        vmBoleta.onKilometrosChange("41")
        assertNull(vmBoleta.estado.value.boleta)
        vmBoleta.cotizar(admin)
        assertEquals("B-000002", vmBoleta.generarBoleta(admin)!!.numero)
        assertEquals(2, vmBoleta.boletas.value.size)
    }

    @Test
    fun `cada perfil ve las boletas que le corresponden`() {
        cotizarConConductor()
        vmBoleta.generarBoleta(admin)
        val otro = Usuario(8, "Conductor Uno", "c1@teqruta.cl", Rol.CONDUCTOR, true, "", "", jefeId = 2)
        val jefe = Usuario(2, "Jefa", "j@teqruta.cl", Rol.JEFE_SERVICIO, true, "", "")
        assertEquals(1, vmBoleta.boletasVisibles(jefe).size)
        assertTrue(vmBoleta.boletasVisibles(otro).isEmpty())
    }
}
