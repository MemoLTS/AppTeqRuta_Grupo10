package com.example.teqruta.data.remoto

import com.example.teqruta.data.RepositorioDatos
import com.example.teqruta.model.EstadoTraslado
import com.example.teqruta.model.Tramo
import com.example.teqruta.model.Traslado
import com.example.teqruta.model.Ubicacion
import com.example.teqruta.model.Usuario
import com.example.teqruta.model.Vehiculo
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

// Qué pasó en una sincronización, para mostrarlo al usuario.
data class ResultadoSincronizacion(
    val trasladosEnviados: Int = 0,
    val trasladosConError: Int = 0,
    val registrosRecibidos: Int = 0,
    val registrosRechazados: Int = 0,
    // Error que cortó la sincronización (sin conexión, token inválido, servidor caído)
    val error: ResultadoApi.Error? = null,
    // Registros de catálogo (usuarios, vehículos, ubicaciones y tramos) que se enviaron al servidor, y los
    // que el servidor rechazó
    val registrosEnviados: Int = 0,
    val registrosConError: Int = 0,
    // Eliminaciones hechas en el teléfono que el servidor ya procesó
    val registrosEliminados: Int = 0
) {
    val completa: Boolean
        get() = error == null && trasladosConError == 0 && registrosRechazados == 0 && registrosConError == 0

    fun mensaje(): String {
        val e = error
        return when {
            e != null && e.tipo == TipoErrorApi.SIN_CONEXION ->
                "Sin conexión con el servidor. Tus datos siguen guardados en el teléfono y se enviarán después."
            e != null && e.tipo == TipoErrorApi.NO_AUTORIZADO ->
                "El servidor no aceptó las credenciales de la app. Revisa el token configurado."
            e != null -> "No se pudo sincronizar: ${e.mensaje}"
            completa && trasladosEnviados == 0 && registrosEnviados == 0 && registrosRecibidos == 0 &&
                registrosEliminados == 0 -> "Todo está al día."
            completa -> "Sincronización lista: $trasladosEnviados traslado(s) y $registrosEnviados registro(s) de catálogo " +
                "enviado(s), $registrosEliminados eliminado(s), $registrosRecibidos registro(s) recibido(s)."
            else -> "Sincronización parcial: ${trasladosEnviados + registrosEnviados} registro(s) enviado(s), " +
                "${trasladosConError + registrosRechazados + registrosConError} registro(s) con problemas."
        }
    }
}

// Sincroniza la base local con los microservicios por REST, en este orden:
//  0) ELIMINA en el servidor lo que se borró en el teléfono (cola de eliminaciones pendientes).
//  1) ENVÍA usuarios, vehículos, ubicaciones y tramos nuevos o modificados (en ese orden por las claves foráneas).
//  2) ENVÍA los traslados ya finalizados (y los que cambiaron de estado después de enviarse).
//  3) RECIBE usuarios, ubicaciones, vehículos y tramos del servidor y los guarda en la base local.
// El servidor es la referencia oficial: lo que recibe en el paso 3 reemplaza la copia local, salvo los
// registros que el servidor rechazó en el paso 1 (así una edición local rechazada no se pierde en silencio).
// La app sigue funcionando con su base local: si no hay red, nada se pierde y se reintenta después.
class SincronizadorRest(
    private val api: ApiTeqRuta,
    private val repo: RepositorioDatos,
    private val almacen: AlmacenSync,
    private val reloj: () -> Long = { System.currentTimeMillis() }
) {
    private val candado = Mutex()

    // Un traslado se vuelve a enviar si cambió de estado (por ejemplo, de "Por validar" a "Validado").
    private fun clave(t: Traslado) = "${t.id}:${t.estado.name}"

    // Un registro de catálogo se vuelve a enviar si cambió cualquiera de sus datos (la clave incluye una huella).
    private fun claveUsuario(u: Usuario) = "usuario:${u.id}:" +
        listOf(u.nombre, u.correo, u.rol.name, u.activo, u.salt, u.hashClave, u.jefeId).joinToString("|").hashCode()

    private fun claveVehiculo(v: Vehiculo) = "vehiculo:${v.id}:" +
        listOf(v.usuarioId, v.patente, v.descripcion, v.tipo.name, v.costoCombustiblePorKmClp,
            v.costoTransportePorKmClp, v.activo, v.costoExtraPorKgClp, v.ultimoUsuarioId).joinToString("|").hashCode()

    private fun claveUbicacion(u: Ubicacion) = "ubicacion:${u.id}:" +
        listOf(u.nombre, u.ciudad, u.direccion, u.tipo.name, u.activa).joinToString("|").hashCode()

    private fun claveTramo(t: Tramo) = "tramo:${t.id}:" +
        listOf(t.origenId, t.destinoId, t.distanciaKm, t.peajeClp, t.activo).joinToString("|").hashCode()

    // Las eliminaciones van de lo más dependiente a lo menos: tramos, luego ubicaciones, luego vehículos.
    private fun ordenEliminacion(clave: String) = when (clave.substringBefore(":")) {
        "tramo" -> 0
        "ubicacion" -> 1
        else -> 2
    }

    // Los técnicos apuntan a su jefe (clave foránea): los jefes y demás usuarios van primero.
    private fun List<Usuario>.jefesPrimero(): List<Usuario> = sortedBy { if (it.jefeId == null) 0 else 1 }

    suspend fun sincronizar(): ResultadoSincronizacion = candado.withLock {
        var trasladosEnviados = 0
        var trasladosConError = 0
        var registrosEnviados = 0
        var registrosConError = 0
        var registrosEliminados = 0
        var recibidos = 0
        var rechazados = 0

        fun resultado(error: ResultadoApi.Error? = null) = ResultadoSincronizacion(
            trasladosEnviados, trasladosConError, recibidos, rechazados, error, registrosEnviados, registrosConError,
            registrosEliminados
        )

        // Sin red o sin autorización seguir intentando no sirve: se corta la sincronización
        fun corta(r: ResultadoApi.Error) = r.tipo == TipoErrorApi.SIN_CONEXION || r.tipo == TipoErrorApi.NO_AUTORIZADO

        val yaEnviados = almacen.enviados()
        val usuariosConError = mutableSetOf<Int>()
        val patentesConError = mutableSetOf<String>()
        val ubicacionesConError = mutableSetOf<Int>()
        val tramosConError = mutableSetOf<Int>()

        // 0) Eliminaciones hechas en el teléfono. Van primero para que lo recibido después no las "reviva".
        val eliminadasAhora = mutableSetOf<String>()    // claves "tipo:id" que el servidor ya borró en esta ronda
        val eliminacionesVivas = mutableSetOf<String>() // las que el servidor no pudo procesar (se reintentan)
        for (clave in repo.eliminacionesPendientes().sortedBy { ordenEliminacion(it) }) {
            val id = clave.substringAfter(":").toIntOrNull()
            if (id == null) {
                repo.eliminacionResuelta(clave)  // clave dañada: se descarta
                continue
            }
            val r = when (clave.substringBefore(":")) {
                "vehiculo" -> api.eliminarVehiculo(id)
                "ubicacion" -> api.eliminarUbicacion(id)
                else -> api.eliminarTramo(id)
            }
            when (r) {
                is ResultadoApi.Exito -> {
                    repo.eliminacionResuelta(clave)
                    eliminadasAhora += clave
                    registrosEliminados++
                }
                is ResultadoApi.Error -> when {
                    corta(r) -> return@withLock resultado(r)
                    // 404: el servidor ya no tenía ese registro (nunca llegó a enviarse o ya se borró)
                    r.codigoHttp == 404 -> {
                        repo.eliminacionResuelta(clave)
                        eliminadasAhora += clave
                    }
                    // Otro 4xx: el servidor lo rechazó (por ejemplo, está en uso). Se descarta la eliminación y
                    // el registro vuelve a la app en la recepción, porque el servidor es la referencia.
                    r.tipo == TipoErrorApi.ERROR_CLIENTE -> {
                        repo.eliminacionResuelta(clave)
                        registrosConError++
                    }
                    // 5xx: se reintenta en la próxima sincronización y mientras tanto no se vuelve a recibir
                    else -> {
                        eliminacionesVivas += clave
                        registrosConError++
                    }
                }
            }
        }
        fun idsEliminacionViva(tipo: String): Set<Int> = eliminacionesVivas
            .filter { it.substringBefore(":") == tipo }
            .mapNotNull { it.substringAfter(":").toIntOrNull() }
            .toSet()

        // 1a) Usuarios nuevos o modificados
        val usuariosPendientes = repo.usuarios.value.jefesPrimero().filter { claveUsuario(it) !in yaEnviados }
        for (usuario in usuariosPendientes) {
            when (val r = api.enviarUsuario(usuario)) {
                is ResultadoApi.Exito -> { almacen.marcarEnviado(claveUsuario(usuario)); registrosEnviados++ }
                is ResultadoApi.Error -> {
                    if (corta(r)) return@withLock resultado(r)
                    registrosConError++
                    usuariosConError += usuario.id
                }
            }
        }

        // 1b) Vehículos nuevos o modificados (el servidor ya conoce a sus dueños). Si se eliminó y se volvió a
        //     crear con el mismo id, se envía aunque sus datos sean idénticos a los de antes.
        val vehiculosPendientes = repo.vehiculos.value.filter {
            claveVehiculo(it) !in yaEnviados || "vehiculo:${it.id}" in eliminadasAhora
        }
        for (vehiculo in vehiculosPendientes) {
            when (val r = api.enviarVehiculo(vehiculo)) {
                is ResultadoApi.Exito -> { almacen.marcarEnviado(claveVehiculo(vehiculo)); registrosEnviados++ }
                is ResultadoApi.Error -> {
                    if (corta(r)) return@withLock resultado(r)
                    registrosConError++
                    patentesConError += vehiculo.patente
                }
            }
        }

        // 1c) Ubicaciones y tramos nuevos o modificados (los tramos referencian ubicaciones)
        val ubicacionesPendientes = repo.ubicaciones.value.filter {
            claveUbicacion(it) !in yaEnviados || "ubicacion:${it.id}" in eliminadasAhora
        }
        for (ubicacion in ubicacionesPendientes) {
            when (val r = api.enviarUbicacion(ubicacion)) {
                is ResultadoApi.Exito -> { almacen.marcarEnviado(claveUbicacion(ubicacion)); registrosEnviados++ }
                is ResultadoApi.Error -> {
                    if (corta(r)) return@withLock resultado(r)
                    registrosConError++
                    ubicacionesConError += ubicacion.id
                }
            }
        }
        val tramosPendientes = repo.tramos.value.filter {
            claveTramo(it) !in yaEnviados || "tramo:${it.id}" in eliminadasAhora
        }
        for (tramo in tramosPendientes) {
            when (val r = api.enviarTramo(tramo)) {
                is ResultadoApi.Exito -> { almacen.marcarEnviado(claveTramo(tramo)); registrosEnviados++ }
                is ResultadoApi.Error -> {
                    if (corta(r)) return@withLock resultado(r)
                    registrosConError++
                    tramosConError += tramo.id
                }
            }
        }

        // 2) Traslados finalizados. Los que siguen en curso se quedan en el teléfono.
        val pendientes = repo.traslados.value.filter {
            it.estado != EstadoTraslado.EN_CURSO && clave(it) !in yaEnviados
        }
        for (traslado in pendientes) {
            when (val r = api.enviarTraslado(traslado)) {
                is ResultadoApi.Exito -> {
                    almacen.marcarEnviado(clave(traslado))
                    trasladosEnviados++
                }
                is ResultadoApi.Error -> {
                    if (corta(r)) return@withLock resultado(r)
                    // Un traslado rechazado por el servidor no debe impedir que se envíen los demás.
                    trasladosConError++
                }
            }
        }

        // 3) Recepción, en este orden por las claves foráneas: los vehículos referencian a sus
        //    usuarios y los tramos referencian ubicaciones.
        when (val r = api.obtenerUsuarios()) {
            is ResultadoApi.Exito -> {
                val (ok, mal) = aplicar(r.valor.filter { it.id !in usuariosConError }.jefesPrimero()) { remoto ->
                    val local = repo.usuarios.value.firstOrNull { it.id == remoto.id }
                    // El correo es único: si otro usuario local ya lo tiene, no se pisa (y se informa)
                    check(repo.usuarios.value.none { it.id != remoto.id && it.correo.equals(remoto.correo, ignoreCase = true) }) {
                        "El correo ya pertenece a otro usuario local"
                    }
                    // Sin clave en lo recibido, se conserva la que ya había en el teléfono
                    val conClave = if (remoto.hashClave.isBlank() || remoto.salt.isBlank()) {
                        remoto.copy(salt = local?.salt ?: "", hashClave = local?.hashClave ?: "")
                    } else remoto
                    // Lo que viene del servidor ya está en el servidor: no hace falta reenviarlo
                    almacen.marcarEnviado(claveUsuario(repo.guardarUsuario(conClave)))
                }
                recibidos += ok; rechazados += mal
            }
            is ResultadoApi.Error -> return@withLock resultado(r)
        }
        when (val r = api.obtenerUbicaciones()) {
            is ResultadoApi.Exito -> {
                val vivas = idsEliminacionViva("ubicacion")
                val (ok, mal) = aplicar(r.valor.filter { it.id !in ubicacionesConError && it.id !in vivas }) {
                    almacen.marcarEnviado(claveUbicacion(repo.guardarUbicacion(it)))
                }
                recibidos += ok; rechazados += mal
            }
            is ResultadoApi.Error -> return@withLock resultado(r)
        }
        when (val r = api.obtenerVehiculos()) {
            is ResultadoApi.Exito -> {
                val vivas = idsEliminacionViva("vehiculo")
                val (ok, mal) = aplicar(r.valor.filter { it.patente !in patentesConError && it.id !in vivas }) { v ->
                    // La patente es única en la base local: si ya existe con otro id, se conserva
                    // el id local para no romper la restricción (los traslados usan la patente).
                    val local = repo.vehiculoPorPatente(v.patente)
                    val guardado = repo.guardarVehiculo(if (local != null && local.id != v.id) v.copy(id = local.id) else v)
                    almacen.marcarEnviado(claveVehiculo(guardado))
                }
                recibidos += ok; rechazados += mal
            }
            is ResultadoApi.Error -> return@withLock resultado(r)
        }
        when (val r = api.obtenerTramos()) {
            is ResultadoApi.Exito -> {
                val vivas = idsEliminacionViva("tramo")
                val (ok, mal) = aplicar(r.valor.filter { it.id !in tramosConError && it.id !in vivas }) {
                    almacen.marcarEnviado(claveTramo(repo.guardarTramo(it)))
                }
                recibidos += ok; rechazados += mal
            }
            is ResultadoApi.Error -> return@withLock resultado(r)
        }

        almacen.guardarUltimaSincronizacion(reloj())
        resultado()
    }

    // Guarda cada registro por separado: si la base rechaza uno (por una clave foránea o un dato
    // inválido) se cuenta como rechazado y los demás se guardan igual.
    private fun <T> aplicar(lista: List<T>, guardar: (T) -> Unit): Pair<Int, Int> {
        var ok = 0
        var mal = 0
        for (item in lista) {
            try {
                guardar(item)
                ok++
            } catch (e: RuntimeException) {
                mal++
            }
        }
        return ok to mal
    }
}
