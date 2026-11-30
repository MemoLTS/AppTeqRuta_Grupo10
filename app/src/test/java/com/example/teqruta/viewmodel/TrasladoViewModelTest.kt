package com.example.teqruta.viewmodel

import com.example.teqruta.data.DatosIniciales
import com.example.teqruta.data.PersistenciaEnMemoria
import com.example.teqruta.data.RepositorioDatos
import com.example.teqruta.model.EstadoTraslado
import com.example.teqruta.model.Usuario
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

// Flujo completo del traslado: iniciar (técnico) → finalizar (técnico) → validar/rechazar (jefe).
// Datos de ejemplo: conductor 8 (jefe 2) con BCDF12 (150 $/km); tramo Sede(1) → Chillán(3) = 112 km + $3.200 de peaje.
class TrasladoViewModelTest {

    @get:Rule val principal = ReglaDispatcherPrincipal()

    private val persistencia = PersistenciaEnMemoria(
        usuarios = DatosIniciales.usuarios(),
        vehiculos = DatosIniciales.vehiculos(),
        ubicaciones = DatosIniciales.ubicaciones(),
        tramos = DatosIniciales.tramos()
    )
    private val repo = RepositorioDatos(persistencia)
    private var ahora = 1_000_000L
    private val vm = TrasladoViewModel(repo, reloj = { ahora })

    private fun usuario(id: Int): Usuario = repo.usuarios.value.first { it.id == id }
    private val tecnico get() = usuario(8)  // conductor con BCDF12
    private val otroTecnico get() = usuario(5)
    private val jefe get() = usuario(2)
    private val otroJefe get() = usuario(3)
    private val gerencia get() = usuario(7)

    private fun iniciar(actor: Usuario = tecnico, patente: String = "BCDF12", origen: Int = 1, destino: Int = 3): Boolean {
        vm.prepararNuevo(actor)
        vm.onPatenteChange(patente)
        vm.onOrigenChange(origen)
        vm.onDestinoChange(destino)
        return vm.iniciarTraslado(actor)
    }

    private fun finalizar(actor: Usuario = tecnico, distancia: String = "112", gasto: String = ""): Boolean {
        vm.prepararFinalizar()
        vm.onDistanciaChange(distancia)
        vm.onGastoChange(gasto)
        return vm.finalizarTraslado(actor)
    }

    private fun trasladoPendiente(): Int {
        assertTrue(iniciar()); assertTrue(finalizar())
        return repo.traslados.value.single().id
    }

    // ---------- Preparar ----------

    @Test fun `prepararNuevo propone la sede como origen cuando no hay historial`() {
        vm.prepararNuevo(tecnico)
        assertEquals(1, vm.nuevo.value.origenId)
        assertEquals("", vm.nuevo.value.patente)
    }

    @Test fun `prepararNuevo propone el ultimo destino y la ultima patente`() {
        trasladoPendiente()
        vm.prepararNuevo(tecnico)
        assertEquals(3, vm.nuevo.value.origenId)
        assertEquals("BCDF12", vm.nuevo.value.patente)
    }

    @Test fun `la patente se normaliza al escribirla`() {
        vm.onPatenteChange(" bc-df 12 ")
        assertEquals("BCDF12", vm.nuevo.value.patente)
    }

    @Test fun `tramoOficial devuelve el tramo o null`() {
        assertEquals(112.0, vm.tramoOficial(1, 3)!!.distanciaKm, 0.0)
        assertEquals(112.0, vm.tramoOficial(3, 1)!!.distanciaKm, 0.0)  // en ambos sentidos
        assertNull(vm.tramoOficial(2, 4))
        assertNull(vm.tramoOficial(1, 1))
        assertNull(vm.tramoOficial(null, 3))
    }

    // ---------- Iniciar ----------

    @Test fun `iniciar un traslado valido lo deja en curso`() {
        assertTrue(iniciar())
        val t = vm.trasladoEnCurso(tecnico)!!
        assertEquals(EstadoTraslado.EN_CURSO, t.estado)
        assertEquals("BCDF12", t.patente)
        assertEquals(1_000_000L, t.inicioMs)
        assertEquals(tecnico.id, t.tecnicoId)
    }

    @Test fun `iniciar deja el formulario vacio`() {
        iniciar()
        assertEquals("", vm.nuevo.value.patente)
        assertNull(vm.nuevo.value.origenId)
    }

    @Test fun `solo quien registra traslados puede iniciar`() {
        for (actor in listOf(jefe, gerencia, usuario(1))) assertFalse(iniciar(actor))
        assertTrue(repo.traslados.value.isEmpty())
    }

    @Test fun `no se puede iniciar otro mientras hay uno en curso`() {
        iniciar()
        assertFalse(iniciar())
        assertTrue(vm.nuevo.value.errores["general"]!!.contains("en curso"))
        assertEquals(1, repo.traslados.value.size)
    }

    @Test fun `patente desconocida se rechaza`() {
        assertFalse(iniciar(patente = "ZZZZ99"))
        assertTrue(vm.nuevo.value.errores["patente"]!!.contains("No hay un vehículo"))
    }

    @Test fun `patente con formato invalido se rechaza`() {
        assertFalse(iniciar(patente = "123"))
        assertNotNull(vm.nuevo.value.errores["patente"])
    }

    @Test fun `un tecnico no puede usar el vehiculo de otro usuario`() {
        assertFalse(iniciar(patente = "GHJK34"))  // pertenece al técnico 5
        assertTrue(vm.nuevo.value.errores["patente"]!!.contains("otro usuario"))
    }

    @Test fun `cada tecnico puede usar el suyo`() {
        assertTrue(iniciar(actor = otroTecnico, patente = "GHJK34"))
    }

    @Test fun `un vehiculo desactivado no se puede usar`() {
        repo.guardarVehiculo(repo.vehiculos.value.first { it.patente == "BCDF12" }.copy(activo = false))
        assertFalse(iniciar())
        assertTrue(vm.nuevo.value.errores["patente"]!!.contains("desactivado"))
    }

    @Test fun `origen y destino son obligatorios`() {
        vm.prepararNuevo(tecnico)
        vm.onPatenteChange("BCDF12")
        vm.onOrigenChange(99)
        assertFalse(vm.iniciarTraslado(tecnico))
        assertEquals(setOf("origen", "destino"), vm.nuevo.value.errores.keys)
    }

    @Test fun `destino igual al origen se rechaza`() {
        assertFalse(iniciar(origen = 1, destino = 1))
        assertTrue(vm.nuevo.value.errores["destino"]!!.contains("distinto"))
    }

    @Test fun `sin tramo oficial entre las ubicaciones se rechaza`() {
        assertFalse(iniciar(origen = 2, destino = 4))
        assertTrue(vm.nuevo.value.errores["destino"]!!.contains("tramo oficial"))
    }

    @Test fun `una ubicacion desactivada no sirve`() {
        repo.guardarUbicacion(repo.ubicaciones.value.first { it.id == 3 }.copy(activa = false))
        assertFalse(iniciar())
    }

    @Test fun `cambiar el origen borra su error`() {
        iniciar(origen = 99)
        vm.onOrigenChange(1)
        assertFalse("origen" in vm.nuevo.value.errores)
    }

    // ---------- Finalizar ----------

    @Test fun `finalizar calcula el costo con el tramo oficial`() {
        iniciar()
        assertTrue(finalizar(distancia = "112"))
        val t = repo.traslados.value.single()
        assertEquals(EstadoTraslado.PENDIENTE_VALIDACION, t.estado)
        assertEquals(112 * 150 + 3_200, t.calculo!!.costoTotalClp)  // 20.000
        assertFalse(t.hayDesviacion)
        assertNull(vm.trasladoEnCurso(tecnico))
    }

    @Test fun `una distancia declarada muy distinta marca desviacion`() {
        iniciar()
        finalizar(distancia = "150")
        assertTrue(repo.traslados.value.single().hayDesviacion)
    }

    @Test fun `la distancia acepta coma decimal`() {
        iniciar()
        assertTrue(finalizar(distancia = "112,5"))
        assertEquals(112.5, repo.traslados.value.single().distanciaKm!!, 0.0)
    }

    @Test fun `el gasto del vehiculo es opcional pero se guarda si se informa`() {
        iniciar()
        finalizar(gasto = "15000")
        assertEquals(15_000, repo.traslados.value.single().gastoVehiculoClp)
    }

    @Test fun `distancia vacia o invalida no finaliza`() {
        iniciar()
        for (mala in listOf("", "abc", "0", "-5")) {
            assertFalse(mala, finalizar(distancia = mala))
            assertNotNull(mala, vm.finalizar.value.errores["distancia"])
        }
        assertNotNull(vm.trasladoEnCurso(tecnico))
    }

    @Test fun `gasto invalido no finaliza`() {
        iniciar()
        assertFalse(finalizar(gasto = "-1"))
        assertNotNull(vm.finalizar.value.errores["gasto"])
    }

    @Test fun `sin traslado en curso no hay nada que finalizar`() {
        assertFalse(finalizar())
    }

    @Test fun `un tecnico no finaliza el traslado de otro`() {
        iniciar()
        assertFalse(finalizar(actor = otroTecnico))
        assertNotNull(vm.trasladoEnCurso(tecnico))
    }

    @Test fun `un traslado ya iniciado se puede finalizar aunque el tramo se desactive despues`() {
        iniciar()
        repo.guardarTramo(repo.tramos.value.first { it.origenId == 1 && it.destinoId == 3 }.copy(activo = false))
        assertTrue(finalizar())
    }

    @Test fun `la hora de fin sale del reloj`() {
        iniciar()
        ahora = 2_000_000L
        finalizar()
        assertEquals(2_000_000L, repo.traslados.value.single().finMs)
    }

    // ---------- Validación del jefe ----------

    @Test fun `el jefe del tecnico valida el traslado`() {
        val id = trasladoPendiente()
        assertTrue(vm.validarTraslado(jefe, id))
        val t = repo.traslados.value.single()
        assertEquals(EstadoTraslado.VALIDADO, t.estado)
        assertEquals(jefe.id, t.validadoPorId)
    }

    @Test fun `otro jefe, el tecnico y gerencia no pueden validar`() {
        val id = trasladoPendiente()
        assertFalse(vm.validarTraslado(otroJefe, id))
        assertFalse(vm.validarTraslado(tecnico, id))
        assertFalse(vm.validarTraslado(gerencia, id))
        assertEquals(EstadoTraslado.PENDIENTE_VALIDACION, repo.traslados.value.single().estado)
    }

    @Test fun `validar un id inexistente falla`() = assertFalse(vm.validarTraslado(jefe, 999))

    @Test fun `un traslado ya resuelto no se puede validar otra vez`() {
        val id = trasladoPendiente()
        vm.validarTraslado(jefe, id)
        assertFalse(vm.validarTraslado(jefe, id))
    }

    @Test fun `rechazar exige un motivo`() {
        val id = trasladoPendiente()
        vm.abrirRechazo(jefe, id)
        assertNotNull(vm.rechazo.value)
        assertFalse(vm.confirmarRechazo(jefe))
        assertNotNull(vm.rechazo.value!!.error)
        assertEquals(EstadoTraslado.PENDIENTE_VALIDACION, repo.traslados.value.single().estado)
    }

    @Test fun `rechazar con motivo guarda el motivo recortado`() {
        val id = trasladoPendiente()
        vm.abrirRechazo(jefe, id)
        vm.onMotivoChange("  Distancia no corresponde al tramo  ")
        assertTrue(vm.confirmarRechazo(jefe))
        val t = repo.traslados.value.single()
        assertEquals(EstadoTraslado.RECHAZADO, t.estado)
        assertEquals("Distancia no corresponde al tramo", t.motivoRechazo)
        assertNull(vm.rechazo.value)
    }

    @Test fun `quien no puede validar no abre el rechazo`() {
        val id = trasladoPendiente()
        vm.abrirRechazo(otroJefe, id)
        assertNull(vm.rechazo.value)
        vm.abrirRechazo(tecnico, id)
        assertNull(vm.rechazo.value)
    }

    @Test fun `cambiar el motivo borra el error`() {
        val id = trasladoPendiente()
        vm.abrirRechazo(jefe, id)
        vm.confirmarRechazo(jefe)
        vm.onMotivoChange("x")
        assertNull(vm.rechazo.value!!.error)
    }

    @Test fun `cerrarRechazo descarta el formulario`() {
        val id = trasladoPendiente()
        vm.abrirRechazo(jefe, id)
        vm.cerrarRechazo()
        assertNull(vm.rechazo.value)
    }

    @Test fun `confirmar sin formulario abierto no hace nada`() = assertFalse(vm.confirmarRechazo(jefe))

    // ---------- Datos expuestos ----------

    @Test fun `datos incluye los traslados y las busquedas por id`() {
        trasladoPendiente()
        val d = vm.datos.value
        assertEquals(1, d.traslados.size)
        assertEquals("Conductor Uno", d.usuariosPorId[8]?.nombre)
        assertEquals(8, d.vehiculosPorPatente["BCDF12"]?.usuarioId)
        assertEquals("Chillán", d.ubicacionesPorId[3]?.ciudad)
    }

    @Test fun `limpiarFormularios deja todo vacio`() {
        iniciar(origen = 99)
        vm.onDistanciaChange("5")
        vm.limpiarFormularios()
        assertEquals("", vm.nuevo.value.patente)
        assertEquals("", vm.finalizar.value.distanciaKm)
        assertNull(vm.rechazo.value)
    }
}
