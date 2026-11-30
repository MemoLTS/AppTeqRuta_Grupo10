package com.example.teqruta.data.remoto

import com.example.teqruta.data.ApiFalsa
import com.example.teqruta.data.AlmacenSyncMemoria
import com.example.teqruta.data.persistenciaDePrueba
import com.example.teqruta.data.repositorioDePrueba
import com.example.teqruta.model.EstadoTraslado
import com.example.teqruta.model.Rol
import com.example.teqruta.model.TipoUbicacion
import com.example.teqruta.model.TipoVehiculo
import com.example.teqruta.model.Tramo
import com.example.teqruta.model.Ubicacion
import com.example.teqruta.model.Usuario
import com.example.teqruta.model.Vehiculo
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SincronizadorRestTest {

    private val persistencia = persistenciaDePrueba()
    private val repo = repositorioDePrueba(persistencia)
    private val api = ApiFalsa()
    private val almacen = AlmacenSyncMemoria()
    private val sincronizador = SincronizadorRest(api, repo, almacen, reloj = { 777L })

    // Un traslado de la sede a Chillán ya finalizado (queda "Por validar")
    private fun trasladoFinalizado(inicio: Long = 1_000) {
        val t = repo.iniciarTraslado(4, "BCDF12", 1, 3, inicio)
        repo.finalizarTraslado(t.id, 112.0, null, inicio + 1_000)
    }

    private fun sincronizar() = runBlocking { sincronizador.sincronizar() }

    // ---------- Envío de traslados ----------

    @Test
    fun `envia solo los traslados finalizados y deja en el telefono el que sigue en curso`() {
        trasladoFinalizado(inicio = 1_000)
        repo.iniciarTraslado(4, "BCDF12", 3, 1, 9_000) // sigue en curso
        val r = sincronizar()
        assertEquals(1, r.trasladosEnviados)
        assertEquals(EstadoTraslado.PENDIENTE_VALIDACION, api.enviados.single().estado)
        assertTrue(r.completa)
    }

    @Test
    fun `no reenvia lo que el servidor ya recibio`() {
        trasladoFinalizado()
        sincronizar()
        val segunda = sincronizar()
        assertEquals(1, api.enviados.size)
        assertEquals(0, segunda.trasladosEnviados)
    }

    @Test
    fun `reenvia un traslado cuando cambia de estado`() {
        trasladoFinalizado()
        sincronizar()
        repo.resolverTraslado(1, true, jefeId = 2, motivo = null, ahoraMs = 5_000)
        val r = sincronizar()
        assertEquals(1, r.trasladosEnviados)
        assertEquals(listOf(EstadoTraslado.PENDIENTE_VALIDACION, EstadoTraslado.VALIDADO), api.enviados.map { it.estado })
    }

    @Test
    fun `sin conexion corta la sincronizacion y no se pierde ningun dato`() {
        trasladoFinalizado()
        api.respuestaEnvio = { ResultadoApi.Error(TipoErrorApi.SIN_CONEXION, "sin red") }

        val r = sincronizar()
        assertEquals(TipoErrorApi.SIN_CONEXION, r.error!!.tipo)
        assertFalse(r.completa)
        // el traslado (clave "1:PENDIENTE_VALIDACION") no quedó marcado como enviado
        assertTrue(almacen.enviados().none { it.startsWith("1:") })
        assertNull(almacen.ultimaSincronizacionMs())
        // no se pidieron catálogos: sin red no tiene sentido seguir
        assertEquals(0, api.pedidasUbicaciones)
        // el traslado sigue guardado localmente
        assertEquals(1, repo.traslados.value.size)

        // al volver la red, el mismo traslado se envía
        api.respuestaEnvio = { ResultadoApi.Exito(Unit) }
        val segunda = sincronizar()
        assertEquals(1, segunda.trasladosEnviados)
        assertTrue(segunda.completa)
    }

    @Test
    fun `un traslado rechazado por el servidor no bloquea a los demas y se reintenta despues`() {
        trasladoFinalizado(inicio = 1_000)
        trasladoFinalizado(inicio = 10_000)
        api.respuestaEnvio = { t ->
            if (t.id == 1) ResultadoApi.Error(TipoErrorApi.ERROR_CLIENTE, "dato inválido", 422)
            else ResultadoApi.Exito(Unit)
        }

        val r = sincronizar()
        assertEquals(1, r.trasladosEnviados)
        assertEquals(1, r.trasladosConError)
        assertFalse(r.completa)
        assertEquals(listOf(2), api.enviados.map { it.id })
        // sí se siguió con los catálogos
        assertEquals(1, api.pedidasUbicaciones)

        api.respuestaEnvio = { ResultadoApi.Exito(Unit) }
        assertEquals(1, sincronizar().trasladosEnviados)
        assertEquals(listOf(2, 1), api.enviados.map { it.id })
    }

    @Test
    fun `un error de autorizacion corta el envio`() {
        trasladoFinalizado(inicio = 1_000)
        trasladoFinalizado(inicio = 10_000)
        api.respuestaEnvio = { ResultadoApi.Error(TipoErrorApi.NO_AUTORIZADO, "token", 401) }
        val r = sincronizar()
        assertEquals(TipoErrorApi.NO_AUTORIZADO, r.error!!.tipo)
        assertTrue(api.enviados.isEmpty())
    }

    // ---------- Recepción de catálogos ----------

    @Test
    fun `guarda en la base local los catalogos que entrega el servidor`() {
        val nueva = Ubicacion(9, "Bodega Nueva", "Talca", "Calle 123", TipoUbicacion.CLIENTE)
        api.ubicaciones = ResultadoApi.Exito(listOf(nueva))
        api.vehiculos = ResultadoApi.Exito(listOf(Vehiculo(10, 4, "WXYZ12", "Camión", TipoVehiculo.EMPRESA, 200.0, 300.0)))
        api.tramos = ResultadoApi.Exito(listOf(Tramo(20, 1, 9, 250.0, 7_000)))

        val r = sincronizar()
        assertEquals(3, r.registrosRecibidos)
        assertTrue(repo.ubicaciones.value.contains(nueva))
        assertEquals("WXYZ12", repo.vehiculoPorPatente("wxyz12")?.patente)
        assertEquals(250.0, repo.tramoEntre(9, 1)!!.distanciaKm, 0.0)
    }

    @Test
    fun `el servidor puede actualizar un registro existente por su id`() {
        val tramo = repo.tramoEntre(1, 3)!!
        api.tramos = ResultadoApi.Exito(listOf(tramo.copy(distanciaKm = 115.0)))
        sincronizar()
        assertEquals(115.0, repo.tramoEntre(1, 3)!!.distanciaKm, 0.0)
        assertEquals(6, repo.tramos.value.size)
    }

    @Test
    fun `un vehiculo con patente ya existente conserva su id local y no se duplica`() {
        // El servidor lo conoce con otro id (99), pero la patente ya existe localmente con id 1
        api.vehiculos = ResultadoApi.Exito(listOf(Vehiculo(99, 4, "BCDF12", "Camión renovado", TipoVehiculo.EMPRESA, 120.0, 200.0)))
        sincronizar()

        val bcdf = repo.vehiculos.value.filter { it.patente == "BCDF12" }
        assertEquals(1, bcdf.size)
        assertEquals(1, bcdf.single().id)
        assertEquals(200.0, bcdf.single().costoTransportePorKmClp, 0.0)
        assertEquals(3, repo.vehiculos.value.size)
    }

    @Test
    fun `un registro que la base rechaza se cuenta y no impide guardar los demas`() {
        persistencia.rechazar = { it is Tramo && it.id == 50 }
        api.tramos = ResultadoApi.Exito(listOf(Tramo(50, 1, 4, 10.0, 0), Tramo(51, 1, 5, 20.0, 0)))

        val r = sincronizar()
        assertEquals(1, r.registrosRecibidos)
        assertEquals(1, r.registrosRechazados)
        assertFalse(r.completa)
        assertEquals(20.0, repo.tramoEntre(1, 5)!!.distanciaKm, 0.0)
        assertNull(repo.tramos.value.firstOrNull { it.id == 50 })
    }

    @Test
    fun `un error al pedir vehiculos corta antes de pedir tramos`() {
        api.vehiculos = ResultadoApi.Error(TipoErrorApi.ERROR_SERVIDOR, "caído", 500)
        val r = sincronizar()
        assertEquals(TipoErrorApi.ERROR_SERVIDOR, r.error!!.tipo)
        assertEquals(0, api.pedidosTramos)
        assertNull(almacen.ultimaSincronizacionMs())
    }

    // ---------- Registro de la sincronización ----------

    @Test
    fun `guarda la hora de la ultima sincronizacion exitosa`() {
        sincronizar()
        assertEquals(777L, almacen.ultimaSincronizacionMs())
    }

    @Test
    fun `dos sincronizaciones seguidas no duplican nada`() {
        trasladoFinalizado()
        api.ubicaciones = ResultadoApi.Exito(repo.ubicaciones.value)
        sincronizar()
        val tamanoUbicaciones = repo.ubicaciones.value.size
        sincronizar()
        assertEquals(tamanoUbicaciones, repo.ubicaciones.value.size)
        assertEquals(1, api.enviados.size)
    }

    // ---------- Usuarios y vehículos ----------

    private fun exito() = ResultadoApi.Exito(Unit)
    private fun rechazo(mensaje: String = "rechazado") = ResultadoApi.Error(TipoErrorApi.ERROR_CLIENTE, mensaje, 422)

    @Test
    fun `envia los usuarios y vehiculos locales y no los reenvia si no cambian`() {
        val primera = sincronizar()
        assertEquals(2, api.usuariosEnviados.size)
        assertEquals(3, api.vehiculosEnviados.size)
        // 2 usuarios + 3 vehículos + 5 ubicaciones + 6 tramos de los datos de ejemplo
        assertEquals(16, primera.registrosEnviados)
        assertEquals(5, api.ubicacionesEnviadas.size)
        assertEquals(6, api.tramosEnviados.size)

        val segunda = sincronizar()
        assertEquals(2, api.usuariosEnviados.size)
        assertEquals(3, api.vehiculosEnviados.size)
        assertEquals(0, segunda.registrosEnviados)
    }

    @Test
    fun `reenvia un usuario o un vehiculo cuando cambia`() {
        sincronizar()
        repo.guardarUsuario(repo.usuarios.value.first { it.id == 4 }.copy(nombre = "Tecnico Renombrado"))
        repo.guardarVehiculo(repo.vehiculos.value.first { it.id == 1 }.copy(costoTransportePorKmClp = 160.0))

        val r = sincronizar()
        assertEquals(2, r.registrosEnviados)
        assertEquals("Tecnico Renombrado", api.usuariosEnviados.last().nombre)
        assertEquals(160.0, api.vehiculosEnviados.last().costoTransportePorKmClp, 0.0)
    }

    @Test
    fun `envia a los jefes antes que a los tecnicos que dependen de ellos`() {
        // id 1 es técnico del jefe 2: aunque su id es menor, debe ir después del jefe
        repo.guardarUsuario(Usuario(1, "Tecnico Cero", "t0@x.cl", Rol.TECNICO, true, "s", "h", jefeId = 2))
        sincronizar()
        val orden = api.usuariosEnviados.map { it.id }
        assertTrue(orden.indexOf(2) < orden.indexOf(1))
        assertTrue(orden.indexOf(2) < orden.indexOf(4))
    }

    @Test
    fun `envia usuarios y vehiculos antes que los traslados`() {
        trasladoFinalizado()
        api.respuestaEnvio = { t ->
            // cuando llega el traslado, el servidor ya debe conocer al técnico y su vehículo
            assertTrue(api.usuariosEnviados.any { it.id == t.tecnicoId })
            assertTrue(api.vehiculosEnviados.any { it.patente == t.patente })
            ResultadoApi.Exito(Unit)
        }
        assertEquals(1, sincronizar().trasladosEnviados)
    }

    @Test
    fun `recibe usuarios nuevos y guarda primero a los jefes`() {
        // simula la clave foránea de la base: un técnico no se guarda si su jefe aún no existe
        persistencia.rechazar = { it is Usuario && it.jefeId != null && persistencia.leerUsuarios().none { j -> j.id == it.jefeId } }
        val jefeNuevo = Usuario(10, "Jefe Nuevo", "jefe10@x.cl", Rol.JEFE_SERVICIO, true, "s1", "h1")
        val tecnicoNuevo = Usuario(11, "Tec Nuevo", "tec11@x.cl", Rol.TECNICO, true, "s2", "h2", jefeId = 10)
        api.usuarios = ResultadoApi.Exito(listOf(tecnicoNuevo, jefeNuevo)) // llegan en mal orden

        val r = sincronizar()
        assertEquals(2, r.registrosRecibidos)
        assertEquals(0, r.registrosRechazados)
        assertEquals(tecnicoNuevo, repo.usuarios.value.first { it.id == 11 })
    }

    @Test
    fun `un usuario recibido sin clave conserva la clave local`() {
        val local = repo.usuarios.value.first { it.id == 4 }.copy(salt = "saltLocal", hashClave = "hashLocal")
        repo.guardarUsuario(local)
        api.usuarios = ResultadoApi.Exito(listOf(local.copy(nombre = "Nombre Servidor", salt = "", hashClave = "")))

        sincronizar()
        val u = repo.usuarios.value.first { it.id == 4 }
        assertEquals("Nombre Servidor", u.nombre)
        assertEquals("saltLocal", u.salt)
        assertEquals("hashLocal", u.hashClave)
    }

    @Test
    fun `un usuario recibido con clave reemplaza la clave local`() {
        val local = repo.usuarios.value.first { it.id == 4 }.copy(salt = "saltLocal", hashClave = "hashLocal")
        repo.guardarUsuario(local)
        api.usuarios = ResultadoApi.Exito(listOf(local.copy(salt = "saltServidor", hashClave = "hashServidor")))

        sincronizar()
        val u = repo.usuarios.value.first { it.id == 4 }
        assertEquals("saltServidor", u.salt)
        assertEquals("hashServidor", u.hashClave)
    }

    @Test
    fun `un usuario nuevo sin clave se guarda sin clave y no puede iniciar sesion`() {
        api.usuarios = ResultadoApi.Exito(listOf(Usuario(12, "Sin Clave", "sc@x.cl", Rol.TECNICO, true, "", "")))
        sincronizar()
        val u = repo.usuarios.value.first { it.id == 12 }
        assertEquals("", u.hashClave)
        assertFalse(com.example.teqruta.model.HashContrasena.verificar("Cualquiera123", u.salt, u.hashClave))
    }

    @Test
    fun `un correo que ya usa otro usuario local se rechaza y los demas se guardan`() {
        api.usuarios = ResultadoApi.Exito(
            listOf(
                Usuario(20, "Impostor", "TECNICO1@teqruta.cl", Rol.TECNICO, true, "s", "h"), // correo del usuario 4
                Usuario(21, "Otro", "otro@x.cl", Rol.TECNICO, true, "s", "h")
            )
        )
        val r = sincronizar()
        assertEquals(1, r.registrosRecibidos)
        assertEquals(1, r.registrosRechazados)
        assertFalse(r.completa)
        assertNull(repo.usuarios.value.firstOrNull { it.id == 20 })
        assertNotNull(repo.usuarios.value.firstOrNull { it.id == 21 })
    }

    @Test
    fun `un vehiculo cuyo dueno llega en la misma sincronizacion se guarda`() {
        // simula la clave foránea: el vehículo necesita que su usuario ya exista
        persistencia.rechazar = { it is Vehiculo && persistencia.leerUsuarios().none { u -> u.id == it.usuarioId } }
        api.usuarios = ResultadoApi.Exito(listOf(Usuario(30, "Tec Treinta", "t30@x.cl", Rol.TECNICO, true, "s", "h")))
        api.vehiculos = ResultadoApi.Exito(listOf(Vehiculo(40, 30, "WXYZ12", "Camión", TipoVehiculo.EMPRESA, 100.0, 150.0)))

        val r = sincronizar()
        assertEquals(0, r.registrosRechazados)
        assertEquals(30, repo.vehiculoPorPatente("WXYZ12")!!.usuarioId)
    }

    @Test
    fun `un vehiculo de un usuario que no existe se rechaza`() {
        persistencia.rechazar = { it is Vehiculo && persistencia.leerUsuarios().none { u -> u.id == it.usuarioId } }
        api.vehiculos = ResultadoApi.Exito(listOf(Vehiculo(40, 99, "WXYZ12", "Camión", TipoVehiculo.EMPRESA, 100.0, 150.0)))

        val r = sincronizar()
        assertEquals(1, r.registrosRechazados)
        assertNull(repo.vehiculoPorPatente("WXYZ12"))
    }

    @Test
    fun `lo que llega del servidor no se vuelve a enviar`() {
        api.usuarios = ResultadoApi.Exito(listOf(Usuario(50, "Tec Cincuenta", "t50@x.cl", Rol.TECNICO, true, "s", "h")))
        api.vehiculos = ResultadoApi.Exito(listOf(Vehiculo(60, 50, "PQRS12", "Camión liviano", TipoVehiculo.EMPRESA, 100.0, 150.0)))
        sincronizar()
        sincronizar()
        assertTrue(api.usuariosEnviados.none { it.id == 50 })
        assertTrue(api.vehiculosEnviados.none { it.patente == "PQRS12" })
    }

    @Test
    fun `un usuario que el servidor rechaza no se pisa con la version del servidor y se reintenta`() {
        api.respuestaEnvioUsuario = { u -> if (u.id == 4) rechazo("correo duplicado") else exito() }
        api.usuarios = ResultadoApi.Exito(listOf(repo.usuarios.value.first { it.id == 4 }.copy(nombre = "Version Vieja")))

        val r = sincronizar()
        assertEquals(1, r.registrosConError)
        assertFalse(r.completa)
        // la edición local sigue en el teléfono
        assertEquals("Tecnico Uno", repo.usuarios.value.first { it.id == 4 }.nombre)

        api.respuestaEnvioUsuario = { exito() }
        api.usuarios = ResultadoApi.Exito(emptyList())
        val reintento = sincronizar()
        assertEquals(1, reintento.registrosEnviados)
        assertTrue(reintento.completa)
    }

    @Test
    fun `un vehiculo que el servidor rechaza no se pisa con la version del servidor`() {
        api.respuestaEnvioVehiculo = { v -> if (v.patente == "BCDF12") rechazo() else exito() }
        api.vehiculos = ResultadoApi.Exito(listOf(Vehiculo(1, 4, "BCDF12", "Version Vieja", TipoVehiculo.EMPRESA, 50.0, 60.0)))

        val r = sincronizar()
        assertEquals(1, r.registrosConError)
        assertEquals("Camión de reparto", repo.vehiculoPorPatente("BCDF12")!!.descripcion)
    }

    @Test
    fun `sin conexion al enviar usuarios no se sigue con vehiculos traslados ni catalogos`() {
        trasladoFinalizado()
        api.respuestaEnvioUsuario = { ResultadoApi.Error(TipoErrorApi.SIN_CONEXION, "sin red") }

        val r = sincronizar()
        assertEquals(TipoErrorApi.SIN_CONEXION, r.error!!.tipo)
        assertTrue(api.vehiculosEnviados.isEmpty())
        assertTrue(api.enviados.isEmpty())
        assertEquals(0, api.pedidosUsuarios)
        assertNull(almacen.ultimaSincronizacionMs())
    }

    @Test
    fun `un error de autorizacion al enviar vehiculos corta la sincronizacion`() {
        api.respuestaEnvioVehiculo = { ResultadoApi.Error(TipoErrorApi.NO_AUTORIZADO, "token", 401) }
        val r = sincronizar()
        assertEquals(TipoErrorApi.NO_AUTORIZADO, r.error!!.tipo)
        assertEquals(0, api.pedidosUsuarios)
    }

    @Test
    fun `un error al pedir usuarios corta antes de pedir ubicaciones`() {
        api.usuarios = ResultadoApi.Error(TipoErrorApi.ERROR_SERVIDOR, "caído", 500)
        val r = sincronizar()
        assertEquals(TipoErrorApi.ERROR_SERVIDOR, r.error!!.tipo)
        assertEquals(0, api.pedidasUbicaciones)
    }

    // ---------- Ubicaciones, tramos y eliminaciones ----------

    @Test
    fun `reenvia una ubicacion o un tramo cuando cambia`() {
        sincronizar()
        repo.guardarUbicacion(repo.ubicaciones.value.first().copy(nombre = "Sede Renombrada"))
        repo.guardarTramo(repo.tramos.value.first().copy(peajeClp = 4_500))

        val r = sincronizar()
        assertEquals(2, r.registrosEnviados)
        assertEquals("Sede Renombrada", api.ubicacionesEnviadas.last().nombre)
        assertEquals(4_500, api.tramosEnviados.last().peajeClp)
    }

    @Test
    fun `envia las ubicaciones antes que los tramos`() {
        api.respuestaEnvioTramo = { t ->
            assertTrue(api.ubicacionesEnviadas.any { it.id == t.origenId })
            assertTrue(api.ubicacionesEnviadas.any { it.id == t.destinoId })
            exito()
        }
        assertTrue(sincronizar().completa)
    }

    @Test
    fun `una ubicacion que el servidor rechaza no se pisa con la version del servidor`() {
        val local = repo.ubicaciones.value.first()
        api.respuestaEnvioUbicacion = { u -> if (u.id == local.id) rechazo() else exito() }
        api.ubicaciones = ResultadoApi.Exito(listOf(local.copy(nombre = "Version Vieja")))

        val r = sincronizar()
        assertEquals(1, r.registrosConError)
        assertEquals(local.nombre, repo.ubicaciones.value.first { it.id == local.id }.nombre)
    }

    @Test
    fun `un tramo que el servidor rechaza no se pisa con la version del servidor`() {
        val local = repo.tramos.value.first()
        api.respuestaEnvioTramo = { t -> if (t.id == local.id) rechazo() else exito() }
        api.tramos = ResultadoApi.Exito(listOf(local.copy(distanciaKm = 1.0)))

        val r = sincronizar()
        assertEquals(1, r.registrosConError)
        assertEquals(local.distanciaKm, repo.tramos.value.first { it.id == local.id }.distanciaKm, 0.0)
    }

    @Test
    fun `una eliminacion hecha en el telefono se envia al servidor y se cuenta`() {
        sincronizar()
        assertNull(repo.eliminarTramo(repo.tramos.value.first().id))
        val idTramo = "tramo:" + (repo.eliminacionesPendientes().single().substringAfter(":"))

        val r = sincronizar()
        assertEquals(listOf(idTramo), api.eliminados)
        assertEquals(1, r.registrosEliminados)
        assertTrue(repo.eliminacionesPendientes().isEmpty())
        assertTrue(r.completa)
    }

    @Test
    fun `lo eliminado en el telefono no revive aunque el servidor aun lo tenga`() {
        sincronizar()
        val tramo = repo.tramos.value.first()
        repo.eliminarTramo(tramo.id)
        // el servidor falla (500): la eliminación sigue pendiente y el tramo no debe volver
        api.respuestaEliminar = { ResultadoApi.Error(TipoErrorApi.ERROR_SERVIDOR, "caído", 500) }
        api.tramos = ResultadoApi.Exito(listOf(tramo))

        val r = sincronizar()
        assertFalse(r.completa)
        assertEquals(1, r.registrosConError)
        assertNull(repo.tramos.value.firstOrNull { it.id == tramo.id })
        assertEquals(1, repo.eliminacionesPendientes().size)

        // al volver el servidor se elimina de verdad
        api.respuestaEliminar = { exito() }
        api.tramos = ResultadoApi.Exito(emptyList())
        assertEquals(1, sincronizar().registrosEliminados)
        assertTrue(repo.eliminacionesPendientes().isEmpty())
    }

    @Test
    fun `un 404 al eliminar significa que el servidor ya no lo tenia y se da por resuelto`() {
        sincronizar()
        repo.eliminarTramo(repo.tramos.value.first().id)
        api.respuestaEliminar = { ResultadoApi.Error(TipoErrorApi.ERROR_CLIENTE, "no existe", 404) }

        val r = sincronizar()
        assertTrue(repo.eliminacionesPendientes().isEmpty())
        assertEquals(0, r.registrosConError)
        assertTrue(r.completa)
    }

    @Test
    fun `si el servidor rechaza una eliminacion con 422 el registro vuelve desde el servidor`() {
        sincronizar()
        val tramo = repo.tramos.value.first()
        repo.eliminarTramo(tramo.id)
        api.respuestaEliminar = { rechazo("en uso") }
        api.tramos = ResultadoApi.Exito(listOf(tramo))

        val r = sincronizar()
        assertEquals(1, r.registrosConError)
        assertTrue(repo.eliminacionesPendientes().isEmpty())
        assertNotNull(repo.tramos.value.firstOrNull { it.id == tramo.id })
    }

    @Test
    fun `sin conexion al eliminar se corta y la eliminacion queda pendiente`() {
        repo.eliminarTramo(repo.tramos.value.first().id)
        api.respuestaEliminar = { ResultadoApi.Error(TipoErrorApi.SIN_CONEXION, "sin red") }

        val r = sincronizar()
        assertEquals(TipoErrorApi.SIN_CONEXION, r.error!!.tipo)
        assertEquals(1, repo.eliminacionesPendientes().size)
        assertTrue(api.usuariosEnviados.isEmpty())
    }

    @Test
    fun `elimina primero los tramos, luego las ubicaciones y al final los vehiculos`() {
        sincronizar()
        // una ubicación nueva sin uso, un tramo y un vehículo sin traslados
        val ub = repo.guardarUbicacion(Ubicacion(90, "Bodega Norte", "Rancagua", "Calle 123", TipoUbicacion.CLIENTE, true))
        assertNull(repo.eliminarUbicacion(ub.id))
        assertNull(repo.eliminarTramo(repo.tramos.value.first().id))
        assertNull(repo.eliminarVehiculo(repo.vehiculos.value.first().id))

        sincronizar()
        assertEquals(listOf("tramo", "ubicacion", "vehiculo"), api.peticionesEliminar.map { it.substringBefore(":") })
    }
}
