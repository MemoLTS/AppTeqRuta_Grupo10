package com.example.teqruta.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PanelDesempenoTest {
    private fun usuario(id: Int, rol: Rol, jefeId: Int? = null) =
        Usuario(id, "U$id", "u$id@teqruta.cl", rol, true, "", "", jefeId = jefeId)

    private val admin = usuario(1, Rol.ADMINISTRADOR)
    private val jefe1 = usuario(2, Rol.JEFE_SERVICIO)
    private val jefe2 = usuario(3, Rol.JEFE_SERVICIO)
    private val gerencia = usuario(7, Rol.GERENCIA_FINANZAS)
    private val conductor1 = usuario(8, Rol.CONDUCTOR, 2)
    private val conductor2 = usuario(9, Rol.CONDUCTOR, 3)
    private val usuarios = listOf(admin, jefe1, jefe2, gerencia, conductor1, conductor2)

    private fun vehiculo(id: Int, dueno: Int, patente: String, activo: Boolean = true) =
        Vehiculo(id, dueno, patente, "Camión", TipoVehiculo.EMPRESA, 90.0, 150.0, activo)

    private val vehiculos = listOf(
        vehiculo(1, 8, "AAAA11"), vehiculo(2, 8, "BBBB22"), vehiculo(3, 9, "CCCC33"),
        vehiculo(4, 9, "DDDD44", activo = false)
    )

    private fun traslado(id: Int, conductor: Int, patente: String, estado: EstadoTraslado) =
        Traslado(id, conductor, patente, 1, 2, 0L, estado = estado)

    private val traslados = listOf(
        traslado(1, 8, "AAAA11", EstadoTraslado.EN_CURSO),
        traslado(2, 8, "BBBB22", EstadoTraslado.VALIDADO),
        traslado(3, 8, "BBBB22", EstadoTraslado.VALIDADO),
        traslado(4, 9, "CCCC33", EstadoTraslado.RECHAZADO),
        traslado(5, 9, "CCCC33", EstadoTraslado.PENDIENTE_VALIDACION)
    )

    @Test
    fun `gerencia y administrador ven toda la operacion`() {
        listOf(gerencia, admin).forEach {
            val p = PanelDesempeno.calcular(it, traslados, usuarios, vehiculos)!!
            assertEquals(1, p.enCurso)
            assertEquals(1, p.porValidar)
            assertEquals(2, p.validados)
            assertEquals(1, p.rechazados)
            assertEquals(5, p.totalTraslados)
            assertEquals(2, p.vehiculosDisponibles)  // BBBB22 y CCCC33
            assertEquals(1, p.vehiculosEnUso)         // AAAA11
            assertEquals(1, p.vehiculosInactivos)
            assertEquals(4, p.totalVehiculos)
        }
    }

    @Test
    fun `el jefe ve solo su equipo`() {
        val p = PanelDesempeno.calcular(jefe1, traslados, usuarios, vehiculos)!!
        assertEquals(3, p.totalTraslados)
        assertEquals(0, p.rechazados)
        assertEquals(2, p.totalVehiculos)
        assertEquals(1, p.vehiculosDisponibles)
        assertEquals(1, p.vehiculosEnUso)
    }

    @Test
    fun `el porcentaje de aprobacion usa solo traslados resueltos`() {
        assertEquals(66, PanelDesempeno.calcular(gerencia, traslados, usuarios, vehiculos)!!.aprobacionPorcentaje)
        assertNull(PanelDesempeno.calcular(gerencia, emptyList(), usuarios, vehiculos)!!.aprobacionPorcentaje)
    }

    @Test
    fun `conductores y tecnicos no ven el panel`() {
        assertNull(PanelDesempeno.calcular(conductor1, traslados, usuarios, vehiculos))
    }

    @Test
    fun `un usuario desactivado no ve el panel`() {
        assertNull(PanelDesempeno.calcular(jefe1.copy(activo = false), traslados, usuarios, vehiculos))
    }

    @Test
    fun `sin datos todo queda en cero`() {
        val p = PanelDesempeno.calcular(admin, emptyList(), usuarios, emptyList())!!
        assertEquals(0, p.totalTraslados)
        assertEquals(0, p.totalVehiculos)
    }
}
