package com.example.teqruta.data

import com.example.teqruta.model.HashContrasena
import com.example.teqruta.model.Rol
import com.example.teqruta.model.TipoUbicacion
import com.example.teqruta.model.ValidadorCatalogo
import com.example.teqruta.model.ValidadorUsuario
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

// Los datos de ejemplo con que arranca la app deben cumplir las mismas reglas que se exigen al usuario;
// si alguien los edita mal, estas pruebas lo detectan (y la base SQLite, con sus CHECK/FK, no los rechazaría).
class DatosInicialesTest {

    private val usuarios = DatosIniciales.usuarios()
    private val vehiculos = DatosIniciales.vehiculos()
    private val ubicaciones = DatosIniciales.ubicaciones()
    private val tramos = DatosIniciales.tramos()

    // ---------- Usuarios ----------

    @Test fun `hay nueve usuarios con ids correlativos`() {
        assertEquals((1..9).toList(), usuarios.map { it.id })
    }

    @Test fun `hay al menos un usuario de cada rol`() {
        assertEquals(Rol.values().toSet(), usuarios.map { it.rol }.toSet())
    }

    @Test fun `correos validos y unicos`() {
        usuarios.forEach { assertNull(it.correo, ValidadorUsuario.validarCorreo(it.correo)) }
        assertEquals(usuarios.size, usuarios.map { it.correo.lowercase() }.toSet().size)
    }

    @Test fun `nombres validos y usuarios activos`() {
        usuarios.forEach {
            assertNull(it.nombre, ValidadorUsuario.validarNombre(it.nombre))
            assertTrue(it.activo)
        }
    }

    @Test fun `cada tecnico y conductor tiene como jefe a un jefe de servicio existente`() {
        usuarios.filter { it.rol.esOperativo }.forEach { t ->
            assertEquals(Rol.JEFE_SERVICIO, usuarios.firstOrNull { it.id == t.jefeId }?.rol)
        }
    }

    @Test fun `solo tecnicos y conductores tienen jefe`() {
        usuarios.filter { !it.rol.esOperativo }.forEach { assertNull(it.jefeId) }
    }

    @Test fun `las contrasenas de ejemplo funcionan y estan hasheadas`() {
        val esperadas = mapOf(
            "admin@teqruta.cl" to "Admin123", "jefe1@teqruta.cl" to "Jefe1234", "jefe2@teqruta.cl" to "Jefe1234",
            "tecnico1@teqruta.cl" to "Tecnico123", "tecnico2@teqruta.cl" to "Tecnico123",
            "tecnico3@teqruta.cl" to "Tecnico123", "gerencia@teqruta.cl" to "Gerencia123",
            "conductor1@teqruta.cl" to "Conductor123", "conductor2@teqruta.cl" to "Conductor123"
        )
        usuarios.forEach {
            val clave = esperadas.getValue(it.correo)
            assertTrue(it.correo, HashContrasena.verificar(clave, it.salt, it.hashClave))
            assertNotEquals(clave, it.hashClave)
        }
    }

    @Test fun `cada usuario tiene su propia sal`() {
        assertEquals(usuarios.size, usuarios.map { it.salt }.toSet().size)
    }

    // ---------- Vehículos ----------

    @Test fun `patentes validas y unicas`() {
        vehiculos.forEach { assertNull(it.patente, ValidadorCatalogo.validarPatente(it.patente)) }
        assertEquals(vehiculos.size, vehiculos.map { it.patente }.toSet().size)
    }

    @Test fun `cada vehiculo esta asignado a un tecnico o conductor existente`() {
        val tecnicos = usuarios.filter { it.rol.esOperativo }.map { it.id }.toSet()
        vehiculos.forEach { assertTrue(it.patente, it.usuarioId in tecnicos) }
    }

    @Test fun `cada conductor tiene al menos un vehiculo asignado`() {
        usuarios.filter { it.rol == Rol.CONDUCTOR }.forEach { t ->
            assertTrue(t.nombre, vehiculos.any { it.usuarioId == t.id })
        }
    }

    @Test fun `el combustible por km nunca supera el transporte por km`() {
        vehiculos.forEach {
            assertTrue(it.patente, it.costoCombustiblePorKmClp > 0.0)
            assertTrue(it.patente, it.costoCombustiblePorKmClp <= it.costoTransportePorKmClp)
        }
    }

    @Test fun `el margen por km es transporte menos combustible`() {
        vehiculos.forEach {
            assertEquals(it.costoTransportePorKmClp - it.costoCombustiblePorKmClp, it.margenPorKmClp, 0.0001)
        }
    }

    @Test fun `ids de vehiculos unicos y descripciones validas`() {
        assertEquals(vehiculos.size, vehiculos.map { it.id }.toSet().size)
        vehiculos.forEach { assertNull(ValidadorCatalogo.validarDescripcion(it.descripcion)) }
    }

    // ---------- Ubicaciones y tramos ----------

    @Test fun `hay una sede y varios clientes`() {
        assertEquals(1, ubicaciones.count { it.tipo == TipoUbicacion.SEDE })
        assertTrue(ubicaciones.count { it.tipo == TipoUbicacion.CLIENTE } >= 2)
    }

    @Test fun `ubicaciones validas, activas y con nombres unicos`() {
        ubicaciones.forEach {
            assertNull(ValidadorCatalogo.validarNombreUbicacion(it.nombre))
            assertNull(ValidadorCatalogo.validarCiudad(it.ciudad))
            assertNull(ValidadorCatalogo.validarDireccion(it.direccion))
            assertTrue(it.activa)
        }
        assertEquals(ubicaciones.size, ubicaciones.map { it.nombre.lowercase() }.toSet().size)
    }

    @Test fun `los tramos unen ubicaciones existentes y distintas`() {
        val ids = ubicaciones.map { it.id }.toSet()
        tramos.forEach {
            assertTrue(it.origenId in ids && it.destinoId in ids)
            assertNotEquals(it.origenId, it.destinoId)
        }
    }

    @Test fun `no hay dos tramos entre el mismo par de ubicaciones`() {
        val pares = tramos.map { setOf(it.origenId, it.destinoId) }
        assertEquals(pares.size, pares.toSet().size)
    }

    @Test fun `distancias y peajes dentro de los limites permitidos`() {
        tramos.forEach {
            assertNull(ValidadorCatalogo.validarDistancia(it.distanciaKm.toString()))
            assertNull(ValidadorCatalogo.validarPeaje(it.peajeClp.toString()))
        }
    }

    @Test fun `desde la sede se llega a todas las ubicaciones`() {
        val repo = RepositorioDatos(PersistenciaEnMemoria(tramos = tramos, ubicaciones = ubicaciones))
        val sede = ubicaciones.first { it.tipo == TipoUbicacion.SEDE }.id
        ubicaciones.filter { it.id != sede }.forEach { assertNotNull(it.nombre, repo.tramoEntre(sede, it.id)) }
    }

    // ---------- Persistencia de los datos de ejemplo ----------

    @Test fun `el repositorio carga exactamente los datos que guarda la persistencia`() {
        val repo = repositorioDePrueba(PersistenciaEnMemoria(usuarios, vehiculos, ubicaciones, tramos))
        assertEquals(usuarios, repo.usuarios.value)
        assertEquals(vehiculos, repo.vehiculos.value)
        assertEquals(ubicaciones, repo.ubicaciones.value)
        assertEquals(tramos, repo.tramos.value)
        assertTrue(repo.traslados.value.isEmpty())
    }
}
