package com.example.teqruta.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PoliticaAccesoTest {

    private fun usuario(id: Int, rol: Rol, jefeId: Int? = null, activo: Boolean = true) =
        Usuario(id, "U$id", "u$id@x.cl", rol, activo, salt = "", hashClave = "", jefeId = jefeId)

    private val admin = usuario(1, Rol.ADMINISTRADOR)
    private val jefeA = usuario(2, Rol.JEFE_SERVICIO)
    private val jefeB = usuario(3, Rol.JEFE_SERVICIO)
    private val tecnicoA = usuario(4, Rol.TECNICO, jefeId = 2)
    private val tecnicoB = usuario(5, Rol.TECNICO, jefeId = 3)
    private val gerencia = usuario(6, Rol.GERENCIA_FINANZAS)
    private val todos = listOf(admin, jefeA, jefeB, tecnicoA, tecnicoB, gerencia)

    private fun traslado(id: Int, tecnico: Usuario, estado: EstadoTraslado) = Traslado(
        id = id, tecnicoId = tecnico.id, patente = "BCDF12", origenId = 1, destinoId = 2,
        inicioMs = 0, estado = estado
    )

    private val deA = traslado(1, tecnicoA, EstadoTraslado.PENDIENTE_VALIDACION)
    private val deB = traslado(2, tecnicoB, EstadoTraslado.PENDIENTE_VALIDACION)
    private val lista = listOf(deA, deB)

    @Test
    fun `el tecnico solo ve sus traslados`() {
        assertEquals(listOf(deA), PoliticaAcceso.filtrarVisibles(tecnicoA, lista, todos))
    }

    @Test
    fun `el jefe solo ve los traslados de su equipo`() {
        assertEquals(listOf(deA), PoliticaAcceso.filtrarVisibles(jefeA, lista, todos))
        assertEquals(listOf(deB), PoliticaAcceso.filtrarVisibles(jefeB, lista, todos))
    }

    @Test
    fun `gerencia ve todos y el administrador ninguno`() {
        assertEquals(lista, PoliticaAcceso.filtrarVisibles(gerencia, lista, todos))
        assertTrue(PoliticaAcceso.filtrarVisibles(admin, lista, todos).isEmpty())
    }

    @Test
    fun `solo el jefe del tecnico puede validar un traslado pendiente`() {
        assertTrue(PoliticaAcceso.puedeValidarTraslado(jefeA, deA, tecnicoA))
        assertFalse(PoliticaAcceso.puedeValidarTraslado(jefeB, deA, tecnicoA))
        assertFalse(PoliticaAcceso.puedeValidarTraslado(tecnicoA, deA, tecnicoA))
        assertFalse(PoliticaAcceso.puedeValidarTraslado(gerencia, deA, tecnicoA))
        val yaValidado = deA.copy(estado = EstadoTraslado.VALIDADO)
        assertFalse(PoliticaAcceso.puedeValidarTraslado(jefeA, yaValidado, tecnicoA))
    }

    @Test
    fun `solo el tecnico finaliza su propio traslado en curso`() {
        val enCurso = deA.copy(estado = EstadoTraslado.EN_CURSO)
        assertTrue(PoliticaAcceso.puedeFinalizarTraslado(tecnicoA, enCurso))
        assertFalse(PoliticaAcceso.puedeFinalizarTraslado(tecnicoB, enCurso))
        assertFalse(PoliticaAcceso.puedeFinalizarTraslado(tecnicoA, deA))
    }

    @Test
    fun `los costos y reportes dependen del rol`() {
        assertFalse(PoliticaAcceso.puedeVerCostos(tecnicoA))
        assertTrue(PoliticaAcceso.puedeVerCostos(jefeA))
        assertTrue(PoliticaAcceso.puedeVerReportes(gerencia))
        assertFalse(PoliticaAcceso.puedeVerReportes(jefeA))
    }

    @Test
    fun `solo el administrador gestiona catalogos`() {
        assertTrue(PoliticaAcceso.puedeGestionarCatalogos(admin))
        listOf(tecnicoA, jefeA, gerencia).forEach { assertFalse(PoliticaAcceso.puedeGestionarCatalogos(it)) }
    }

    @Test
    fun `administrador jefes y gerencia registran usuarios y vehiculos`() {
        listOf(admin, jefeA, jefeB, gerencia).forEach {
            assertTrue(PoliticaAcceso.puedeGestionarUsuarios(it))
            assertTrue(PoliticaAcceso.puedeGestionarVehiculos(it))
        }
        listOf(tecnicoA, tecnicoB).forEach {
            assertFalse(PoliticaAcceso.puedeGestionarUsuarios(it))
            assertFalse(PoliticaAcceso.puedeGestionarVehiculos(it))
        }
    }

    @Test
    fun `solo jefes gerencia y administrador ven el panel de desempeno`() {
        listOf(admin, jefeA, gerencia).forEach { assertTrue(PoliticaAcceso.puedeVerPanelDesempeno(it)) }
        listOf(tecnicoA, tecnicoB).forEach { assertFalse(PoliticaAcceso.puedeVerPanelDesempeno(it)) }
    }

    @Test
    fun `solo el administrador puede asignar el rol administrador`() {
        assertTrue(PoliticaAcceso.puedeAsignarRol(admin, Rol.ADMINISTRADOR))
        assertFalse(PoliticaAcceso.puedeAsignarRol(jefeA, Rol.ADMINISTRADOR))
        assertTrue(PoliticaAcceso.puedeAsignarRol(gerencia, Rol.CONDUCTOR))
        assertFalse(PoliticaAcceso.puedeAsignarRol(tecnicoA, Rol.CONDUCTOR))
    }

    @Test
    fun `un usuario desactivado no registra vehiculos`() {
        assertFalse(PoliticaAcceso.puedeGestionarVehiculos(jefeA.copy(activo = false)))
    }

    @Test
    fun `un usuario desactivado pierde todos sus permisos`() {
        val inactivo = tecnicoA.copy(activo = false)
        assertFalse(PoliticaAcceso.puedeRegistrarTraslados(inactivo))
        assertFalse(PoliticaAcceso.puedeVerTraslados(inactivo))
        assertTrue(PoliticaAcceso.filtrarVisibles(inactivo, lista, todos).isEmpty())
    }

    @Test
    fun `un vehiculo solo es usable por su dueno`() {
        val vehiculo = Vehiculo(1, tecnicoA.id, "BCDF12", "Camión", TipoVehiculo.EMPRESA, 90.0, 150.0)
        assertTrue(PoliticaAcceso.esVehiculoDe(tecnicoA, vehiculo))
        assertFalse(PoliticaAcceso.esVehiculoDe(tecnicoB, vehiculo))
    }

    @Test
    fun `boletas visibles segun el rol`() {
        fun boleta(id: Int, emisor: Int) = Boleta(
            id, "B-$id", 0L, emisor, "U$emisor", "AA11BB", "Camión", null, 1.0, 0.0, 0, 0, 0, 0, 0
        )
        val todas = listOf(boleta(1, 4), boleta(2, 5))
        assertEquals(2, PoliticaAcceso.boletasVisibles(admin, todas).size)
        assertEquals(2, PoliticaAcceso.boletasVisibles(jefeA, todas).size)
        assertEquals(2, PoliticaAcceso.boletasVisibles(gerencia, todas).size)
        assertEquals(listOf(1), PoliticaAcceso.boletasVisibles(tecnicoA, todas).map { it.id })
    }
}
