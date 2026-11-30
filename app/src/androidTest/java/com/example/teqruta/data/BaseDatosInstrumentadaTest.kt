package com.example.teqruta.data

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.teqruta.model.CalculoCosto
import com.example.teqruta.model.EstadoTraslado
import com.example.teqruta.model.Rol
import com.example.teqruta.model.TipoUbicacion
import com.example.teqruta.model.TipoVehiculo
import com.example.teqruta.model.Tramo
import com.example.teqruta.model.Traslado
import com.example.teqruta.model.Ubicacion
import com.example.teqruta.model.Usuario
import com.example.teqruta.model.Vehiculo
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

// Pruebas de la base REAL de la app (Room sobre SQLite, vía BaseDatos) en un emulador o dispositivo:
//   ./gradlew connectedDebugAndroidTest
// Cada prueba parte de una base nueva (se borra el archivo antes y después).
@RunWith(AndroidJUnit4::class)
class BaseDatosInstrumentadaTest {

    private val contexto: Context = ApplicationProvider.getApplicationContext()
    private lateinit var bd: BaseDatos

    @Before fun abrir() {
        contexto.deleteDatabase(BaseDatos.NOMBRE)
        bd = BaseDatos.crear(contexto)
    }

    @After fun cerrar() {
        bd.close()
        contexto.deleteDatabase(BaseDatos.NOMBRE)
    }

    private fun vehiculo(id: Int = 10, usuarioId: Int = 4, patente: String = "ZZZZ99", combustible: Double = 80.0, transporte: Double = 120.0) =
        Vehiculo(id, usuarioId, patente, "Vehículo de prueba", TipoVehiculo.EMPRESA, combustible, transporte)

    private fun usuario(id: Int = 20, correo: String = "nuevo@teqruta.cl", jefeId: Int? = 2) =
        Usuario(id, "Usuario Nuevo", correo, Rol.TECNICO, true, "salt", "hash", jefeId)

    private fun traslado(id: Int = 1, patente: String = "BCDF12") = Traslado(
        id = id, tecnicoId = 4, patente = patente, origenId = 1, destinoId = 3, inicioMs = 1_000L
    )

    private fun assertRechaza(bloque: () -> Unit) {
        try {
            bloque()
            fail("La base debía rechazar el registro")
        } catch (e: SQLiteConstraintException) {
            // esperado
        }
    }

    // ---------- Creación y datos de ejemplo ----------

    @Test fun nace_con_los_datos_de_ejemplo() {
        assertEquals(DatosIniciales.usuarios().size, bd.leerUsuarios().size)
        assertEquals(DatosIniciales.vehiculos().size, bd.leerVehiculos().size)
        assertEquals(DatosIniciales.ubicaciones().size, bd.leerUbicaciones().size)
        assertEquals(DatosIniciales.tramos().size, bd.leerTramos().size)
        assertTrue(bd.leerTraslados().isEmpty())
    }

    // ---------- Usuarios ----------

    @Test fun guarda_y_lee_un_usuario_completo() {
        bd.guardarUsuario(usuario())
        assertEquals(usuario(), bd.leerUsuarios().first { it.id == 20 })
    }

    @Test fun guardar_dos_veces_el_mismo_id_actualiza() {
        bd.guardarUsuario(usuario())
        bd.guardarUsuario(usuario().copy(nombre = "Renombrado", activo = false))
        val u = bd.leerUsuarios().filter { it.id == 20 }
        assertEquals(1, u.size)
        assertEquals("Renombrado", u.single().nombre)
        assertFalse(u.single().activo)
    }

    @Test fun el_usuario_conserva_el_jefe_nulo() {
        bd.guardarUsuario(usuario(id = 21, correo = "ger@teqruta.cl", jefeId = null).copy(rol = Rol.GERENCIA_FINANZAS))
        assertNull(bd.leerUsuarios().first { it.id == 21 }.jefeId)
    }

    @Test fun el_correo_es_unico() {
        assertRechaza { bd.guardarUsuario(usuario(id = 30, correo = "admin@teqruta.cl")) }
    }

    @Test fun el_jefe_debe_existir() {
        assertRechaza { bd.guardarUsuario(usuario(jefeId = 999)) }
    }

    // ---------- Vehículos ----------

    @Test fun guarda_y_lee_un_vehiculo_con_sus_dos_costos_y_su_dueno() {
        bd.guardarVehiculo(vehiculo())
        assertEquals(vehiculo(), bd.leerVehiculos().first { it.id == 10 })
    }

    @Test fun combustible_igual_al_transporte_es_valido() {
        bd.guardarVehiculo(vehiculo(combustible = 120.0, transporte = 120.0))
        assertNotNull(bd.leerVehiculos().firstOrNull { it.id == 10 })
    }

    @Test fun el_vehiculo_necesita_un_usuario_existente() {
        assertRechaza { bd.guardarVehiculo(vehiculo(usuarioId = 999)) }
    }

    @Test fun la_patente_es_unica() {
        assertRechaza { bd.guardarVehiculo(vehiculo(id = 11, patente = "BCDF12")) }
    }

    // ---------- Ubicaciones y tramos ----------

    @Test fun guarda_y_lee_una_ubicacion() {
        val u = Ubicacion(50, "Bodega Nueva", "Osorno", "Calle 123", TipoUbicacion.CLIENTE, false)
        bd.guardarUbicacion(u)
        assertEquals(u, bd.leerUbicaciones().first { it.id == 50 })
    }

    @Test fun guarda_y_lee_un_tramo_con_decimales() {
        bd.guardarTramo(Tramo(60, 2, 4, 95.5, 1_500, true))
        assertEquals(Tramo(60, 2, 4, 95.5, 1_500, true), bd.leerTramos().first { it.id == 60 })
    }

    @Test fun el_tramo_necesita_ubicaciones_existentes() {
        assertRechaza { bd.guardarTramo(Tramo(60, 1, 999, 10.0, 0, true)) }
    }

    // ---------- Traslados ----------

    @Test fun guarda_y_lee_un_traslado_en_curso() {
        bd.guardarTraslado(traslado())
        assertEquals(traslado(), bd.leerTraslados().single())
    }

    @Test fun guarda_y_lee_un_traslado_validado_con_su_calculo() {
        val t = traslado().copy(
            finMs = 5_000L, distanciaKm = 112.5, gastoVehiculoClp = 15_000,
            estado = EstadoTraslado.VALIDADO, validadoPorId = 2, resueltoMs = 9_000L,
            calculo = CalculoCosto(112.0, 112.5, 150.0, 16_800, 3_200, 20_000, 0.0044, false, 5_000L)
        )
        bd.guardarTraslado(t)
        assertEquals(t, bd.leerTraslados().single())
    }

    @Test fun un_traslado_rechazado_conserva_su_motivo() {
        val t = traslado().copy(estado = EstadoTraslado.RECHAZADO, validadoPorId = 2, motivoRechazo = "Distancia incorrecta")
        bd.guardarTraslado(t)
        assertEquals("Distancia incorrecta", bd.leerTraslados().single().motivoRechazo)
    }

    @Test fun el_traslado_se_actualiza_por_id() {
        bd.guardarTraslado(traslado())
        bd.guardarTraslado(traslado().copy(estado = EstadoTraslado.PENDIENTE_VALIDACION, finMs = 2_000L))
        assertEquals(1, bd.leerTraslados().size)
        assertEquals(EstadoTraslado.PENDIENTE_VALIDACION, bd.leerTraslados().single().estado)
    }

    @Test fun el_traslado_necesita_una_patente_registrada() {
        assertRechaza { bd.guardarTraslado(traslado(patente = "NOEXISTE1")) }
    }

    @Test fun el_traslado_necesita_un_tecnico_existente() {
        assertRechaza { bd.guardarTraslado(traslado().copy(tecnicoId = 999)) }
    }

    // ---------- Persistencia entre aperturas ----------

    @Test fun los_datos_sobreviven_al_cerrar_y_reabrir_la_base() {
        bd.guardarUsuario(usuario())
        bd.guardarVehiculo(vehiculo())
        bd.guardarTraslado(traslado())
        bd.close()

        val reabierta = BaseDatos.crear(contexto)
        try {
            assertNotNull(reabierta.leerUsuarios().firstOrNull { it.id == 20 })
            assertNotNull(reabierta.leerVehiculos().firstOrNull { it.id == 10 })
            assertEquals(1, reabierta.leerTraslados().size)
            // reabrir no vuelve a cargar los datos de ejemplo
            assertEquals(DatosIniciales.usuarios().size + 1, reabierta.leerUsuarios().size)
        } finally {
            reabierta.close()
        }
    }

    @Test fun el_repositorio_funciona_sobre_la_base_real() {
        val repo = RepositorioDatos(bd)
        val t = repo.iniciarTraslado(4, "BCDF12", 1, 3, 1_000L)
        repo.finalizarTraslado(t.id, 112.0, null, 2_000L)
        val otro = RepositorioDatos(bd)  // como reiniciar la app
        assertEquals(EstadoTraslado.PENDIENTE_VALIDACION, otro.traslados.value.single().estado)
        assertEquals(20_000, otro.traslados.value.single().calculo!!.costoTotalClp)
    }

    @Test fun eliminaUnVehiculoSinTrasladosYLoDejaFueraDeLaBase() {
        bd.guardarVehiculo(vehiculo(id = 10, patente = "ZZZZ99"))
        bd.eliminarVehiculo(10)
        assertTrue(bd.leerVehiculos().none { it.id == 10 })
    }

    @Test fun eliminaUnTramoYSuUbicacionCuandoYaNoSeUsan() {
        val tramo = bd.leerTramos().first()
        bd.eliminarTramo(tramo.id)
        assertTrue(bd.leerTramos().none { it.id == tramo.id })
        // las ubicaciones del tramo siguen existiendo
        assertTrue(bd.leerUbicaciones().any { it.id == tramo.origenId })
    }

    @Test fun eliminarUnIdQueNoExisteNoFalla() {
        bd.eliminarTramo(9_999)
        bd.eliminarUbicacion(9_999)
        bd.eliminarVehiculo(9_999)
    }
}
