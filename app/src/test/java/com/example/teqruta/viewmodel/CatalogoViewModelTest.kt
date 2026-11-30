package com.example.teqruta.viewmodel

import com.example.teqruta.data.PersistenciaEnMemoria
import com.example.teqruta.data.RepositorioDatos
import com.example.teqruta.model.Rol
import com.example.teqruta.model.TipoVehiculo
import com.example.teqruta.model.Usuario
import com.example.teqruta.model.ValidadorCatalogo
import com.example.teqruta.model.Vehiculo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

// El formulario de vehículos del administrador: dueño (usuario por id) y los dos costos por km.
class CatalogoViewModelTest {

    private fun usuario(id: Int, rol: Rol, activo: Boolean = true) =
        Usuario(id, "Usuario $id", "u$id@teqruta.cl", rol, activo, salt = "", hashClave = "")

    private val admin = usuario(1, Rol.ADMINISTRADOR)
    private val jefe = usuario(2, Rol.JEFE_SERVICIO)
    private val tecnico = usuario(4, Rol.TECNICO)
    private val tecnicoInactivo = usuario(5, Rol.TECNICO, activo = false)

    private val persistencia = PersistenciaEnMemoria(usuarios = listOf(admin, jefe, tecnico, tecnicoInactivo))
    private val repo = RepositorioDatos(persistencia)
    private val vm = CatalogoViewModel(repo, reloj = { 0L })

    // Deja en el formulario un vehículo válido; cada prueba cambia lo que necesita
    private fun llenarForm(
        usuarioId: Int? = 4, patente: String = "wxyz12",
        combustible: String = "100", transporte: String = "150"
    ) {
        vm.nuevoVehiculo(admin)
        vm.cambiarVehiculo("usuario") { it.copy(usuarioId = usuarioId) }
        vm.onPatenteVehiculoChange(patente)
        vm.cambiarVehiculo("descripcion") { it.copy(descripcion = "Camión de prueba") }
        vm.onCostoCombustibleChange(combustible)
        vm.onCostoTransporteChange(transporte)
    }

    @Test
    fun `guarda un vehiculo con su usuario y sus dos costos por km`() {
        llenarForm()
        assertTrue(vm.guardarVehiculo(admin))

        val v = repo.vehiculos.value.single()
        assertEquals(4, v.usuarioId)
        assertEquals("WXYZ12", v.patente)
        assertEquals(100.0, v.costoCombustiblePorKmClp, 0.0)
        assertEquals(150.0, v.costoTransportePorKmClp, 0.0)
        assertNull(vm.vehiculoForm.value)
    }

    @Test
    fun `acepta los costos con coma decimal`() {
        llenarForm(combustible = "99,5", transporte = "150,25")
        assertTrue(vm.guardarVehiculo(admin))
        assertEquals(99.5, repo.vehiculos.value.single().costoCombustiblePorKmClp, 0.0)
        assertEquals(150.25, repo.vehiculos.value.single().costoTransportePorKmClp, 0.0)
    }

    @Test
    fun `rechaza un combustible por km mayor al transporte por km`() {
        llenarForm(combustible = "151", transporte = "150")
        assertFalse(vm.guardarVehiculo(admin))

        assertEquals(ValidadorCatalogo.MENSAJE_COMBUSTIBLE_MAYOR, vm.vehiculoForm.value!!.errores["costoCombustible"])
        assertTrue(repo.vehiculos.value.isEmpty())
        // el formulario sigue abierto para corregir
        assertNotNull(vm.vehiculoForm.value)
    }

    @Test
    fun `acepta un combustible igual al transporte`() {
        llenarForm(combustible = "150", transporte = "150")
        assertTrue(vm.guardarVehiculo(admin))
    }

    @Test
    fun `al corregir un costo se limpia el error de la regla`() {
        llenarForm(combustible = "200", transporte = "150")
        vm.guardarVehiculo(admin)
        assertNotNull(vm.vehiculoForm.value!!.errores["costoCombustible"])

        vm.onCostoTransporteChange("250")
        assertTrue(vm.vehiculoForm.value!!.errores.isEmpty())
        assertTrue(vm.guardarVehiculo(admin))
    }

    @Test
    fun `un costo que no es numero se informa en su campo y no como error de la regla`() {
        llenarForm(combustible = "abc", transporte = "150")
        assertFalse(vm.guardarVehiculo(admin))
        val errores = vm.vehiculoForm.value!!.errores
        assertNotNull(errores["costoCombustible"])
        assertNotEquals(ValidadorCatalogo.MENSAJE_COMBUSTIBLE_MAYOR, errores["costoCombustible"])
        assertNull(errores["costoTransporte"])
    }

    @Test
    fun `los dos costos deben ser mayores a cero`() {
        llenarForm(combustible = "0", transporte = "0")
        assertFalse(vm.guardarVehiculo(admin))
        val errores = vm.vehiculoForm.value!!.errores
        assertNotNull(errores["costoCombustible"])
        assertNotNull(errores["costoTransporte"])
    }

    @Test
    fun `el vehiculo debe tener un usuario`() {
        llenarForm(usuarioId = null)
        assertFalse(vm.guardarVehiculo(admin))
        assertNotNull(vm.vehiculoForm.value!!.errores["usuario"])
    }

    @Test
    fun `el usuario del vehiculo debe ser un tecnico`() {
        llenarForm(usuarioId = 2) // jefe de servicio
        assertFalse(vm.guardarVehiculo(admin))
        assertNotNull(vm.vehiculoForm.value!!.errores["usuario"])
    }

    @Test
    fun `no se puede asignar un vehiculo nuevo a un usuario desactivado`() {
        llenarForm(usuarioId = 5)
        assertFalse(vm.guardarVehiculo(admin))
        assertNotNull(vm.vehiculoForm.value!!.errores["usuario"])
    }

    @Test
    fun `un usuario inexistente se rechaza`() {
        llenarForm(usuarioId = 99)
        assertFalse(vm.guardarVehiculo(admin))
        assertNotNull(vm.vehiculoForm.value!!.errores["usuario"])
    }

    @Test
    fun `editar un vehiculo carga su usuario y sus costos`() {
        repo.guardarVehiculo(Vehiculo(0, 4, "BCDF12", "Camión", TipoVehiculo.EMPRESA, 90.0, 150.0))
        vm.editarVehiculo(admin, 1)

        val f = vm.vehiculoForm.value!!
        assertEquals(4, f.usuarioId)
        assertEquals("90.0", f.costoCombustiblePorKm)
        assertEquals("150.0", f.costoTransportePorKm)
    }

    @Test
    fun `al editar se puede cambiar el usuario dueno`() {
        persistencia.guardarUsuario(usuario(6, Rol.TECNICO))
        val repo2 = RepositorioDatos(persistencia)
        val vm2 = CatalogoViewModel(repo2, reloj = { 0L })
        repo2.guardarVehiculo(Vehiculo(0, 4, "BCDF12", "Camión", TipoVehiculo.EMPRESA, 90.0, 150.0))

        vm2.editarVehiculo(admin, 1)
        vm2.cambiarVehiculo("usuario") { it.copy(usuarioId = 6) }
        assertTrue(vm2.guardarVehiculo(admin))
        assertEquals(6, repo2.vehiculos.value.single().usuarioId)
    }

    @Test
    fun `un vehiculo cuyo dueno se desactivo se puede seguir editando sin cambiarlo`() {
        repo.guardarVehiculo(Vehiculo(0, 5, "BCDF12", "Camión", TipoVehiculo.EMPRESA, 90.0, 150.0))
        vm.editarVehiculo(admin, 1)
        vm.onCostoTransporteChange("160")
        assertTrue(vm.guardarVehiculo(admin))
        assertEquals(160.0, repo.vehiculos.value.single().costoTransportePorKmClp, 0.0)
    }

    @Test
    fun `editar tampoco permite que el combustible supere al transporte`() {
        repo.guardarVehiculo(Vehiculo(0, 4, "BCDF12", "Camión", TipoVehiculo.EMPRESA, 90.0, 150.0))
        vm.editarVehiculo(admin, 1)
        vm.onCostoCombustibleChange("151")
        assertFalse(vm.guardarVehiculo(admin))
        assertEquals(90.0, repo.vehiculos.value.single().costoCombustiblePorKmClp, 0.0)
    }

    @Test
    fun `un jefe registra vehiculos pero no ubicaciones ni elimina`() {
        vm.nuevoVehiculo(jefe)
        assertNotNull(vm.vehiculoForm.value)
        vm.cerrarVehiculo()
        llenarForm()
        assertTrue(vm.guardarVehiculo(jefe))
        vm.nuevaUbicacion(jefe)
        assertNull(vm.ubicacionForm.value)
        vm.eliminarVehiculo(jefe, repo.vehiculos.value.single().id)
        assertEquals(1, repo.vehiculos.value.size)
    }

    @Test
    fun `un tecnico no puede crear ni guardar vehiculos`() {
        vm.nuevoVehiculo(tecnico)
        assertNull(vm.vehiculoForm.value)

        llenarForm()
        assertFalse(vm.guardarVehiculo(tecnico))
        assertTrue(repo.vehiculos.value.isEmpty())
    }

    @Test
    fun `la patente no puede repetirse`() {
        repo.guardarVehiculo(Vehiculo(0, 4, "WXYZ12", "Otro", TipoVehiculo.EMPRESA, 90.0, 150.0))
        llenarForm(patente = "WXYZ12")
        assertFalse(vm.guardarVehiculo(admin))
        assertNotNull(vm.vehiculoForm.value!!.errores["patente"])
    }

    private fun assertNotEquals(noEsperado: Any?, real: Any?) =
        org.junit.Assert.assertNotEquals(noEsperado, real)
}
