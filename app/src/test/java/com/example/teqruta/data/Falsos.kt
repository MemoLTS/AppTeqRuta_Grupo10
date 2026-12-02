package com.example.teqruta.data

import com.example.teqruta.data.remoto.AlmacenSync
import com.example.teqruta.data.remoto.ApiTeqRuta
import com.example.teqruta.data.remoto.ResultadoApi
import com.example.teqruta.model.Boleta
import com.example.teqruta.model.Rol
import com.example.teqruta.model.Tramo
import com.example.teqruta.model.Traslado
import com.example.teqruta.model.Ubicacion
import com.example.teqruta.model.Usuario
import com.example.teqruta.model.Vehiculo

// Dobles de prueba: permiten probar el repositorio y la sincronización en la JVM, sin Android ni red.

// Guarda todo en listas (insertar o reemplazar por id, igual que BaseDatos).
// "rechazar" permite simular que la base rechaza un registro (por ejemplo, por una clave foránea).
class PersistenciaEnMemoria(
    usuarios: List<Usuario> = emptyList(),
    vehiculos: List<Vehiculo> = emptyList(),
    ubicaciones: List<Ubicacion> = emptyList(),
    tramos: List<Tramo> = emptyList(),
    traslados: List<Traslado> = emptyList()
) : Persistencia {
    private val u = usuarios.toMutableList()
    private val v = vehiculos.toMutableList()
    private val ub = ubicaciones.toMutableList()
    private val t = tramos.toMutableList()
    private val tr = traslados.toMutableList()
    private val bo = mutableListOf<Boleta>()

    var rechazar: (Any) -> Boolean = { false }

    private fun <T> MutableList<T>.guardar(item: T, id: (T) -> Int) {
        if (rechazar(item as Any)) throw IllegalStateException("La base rechazó el registro")
        val i = indexOfFirst { id(it) == id(item) }
        if (i >= 0) this[i] = item else add(item)
    }

    override fun leerUsuarios() = u.toList()
    override fun leerVehiculos() = v.toList()
    override fun leerUbicaciones() = ub.toList()
    override fun leerTramos() = t.toList()
    override fun leerTraslados() = tr.toList()
    override fun leerBoletas() = bo.toList()

    override fun guardarUsuario(u: Usuario) = this.u.guardar(u) { it.id }
    override fun guardarVehiculo(v: Vehiculo) = this.v.guardar(v) { it.id }
    override fun guardarUbicacion(u: Ubicacion) = ub.guardar(u) { it.id }
    override fun guardarTramo(t: Tramo) = this.t.guardar(t) { it.id }
    override fun guardarTraslado(t: Traslado) = tr.guardar(t) { it.id }
    override fun guardarBoleta(b: Boleta) = bo.guardar(b) { it.id }

    override fun eliminarVehiculo(id: Int) { v.removeAll { it.id == id } }
    override fun eliminarUbicacion(id: Int) { ub.removeAll { it.id == id } }
    override fun eliminarTramo(id: Int) { t.removeAll { it.id == id } }
}

class AlmacenSyncMemoria : AlmacenSync {
    private val claves = mutableSetOf<String>()
    private var ultima: Long? = null
    override fun enviados(): Set<String> = claves.toSet()
    override fun marcarEnviado(clave: String) { claves.add(clave) }
    override fun ultimaSincronizacionMs(): Long? = ultima
    override fun guardarUltimaSincronizacion(ms: Long) { ultima = ms }
}

// API configurable: cada respuesta se puede cambiar y se registra lo que la app envió y pidió.
class ApiFalsa : ApiTeqRuta {
    var usuarios: ResultadoApi<List<Usuario>> = ResultadoApi.Exito(emptyList())
    var ubicaciones: ResultadoApi<List<Ubicacion>> = ResultadoApi.Exito(emptyList())
    var vehiculos: ResultadoApi<List<Vehiculo>> = ResultadoApi.Exito(emptyList())
    var tramos: ResultadoApi<List<Tramo>> = ResultadoApi.Exito(emptyList())
    var respuestaEnvio: (Traslado) -> ResultadoApi<Unit> = { ResultadoApi.Exito(Unit) }

    var respuestaEnvioUsuario: (Usuario) -> ResultadoApi<Unit> = { ResultadoApi.Exito(Unit) }
    var respuestaEnvioVehiculo: (Vehiculo) -> ResultadoApi<Unit> = { ResultadoApi.Exito(Unit) }
    var respuestaEnvioUbicacion: (Ubicacion) -> ResultadoApi<Unit> = { ResultadoApi.Exito(Unit) }
    var respuestaEnvioTramo: (Tramo) -> ResultadoApi<Unit> = { ResultadoApi.Exito(Unit) }
    // Respuesta al eliminar, según la clave "tipo:id" (por ejemplo "vehiculo:3")
    var respuestaEliminar: (String) -> ResultadoApi<Unit> = { ResultadoApi.Exito(Unit) }

    // Traslados, usuarios y vehículos que la app envió con éxito (en el orden en que llegaron)
    val enviados = mutableListOf<Traslado>()
    val usuariosEnviados = mutableListOf<Usuario>()
    val vehiculosEnviados = mutableListOf<Vehiculo>()
    val ubicacionesEnviadas = mutableListOf<Ubicacion>()
    val tramosEnviados = mutableListOf<Tramo>()
    // Claves "tipo:id" de lo que la app pidió eliminar (solo las que el servidor aceptó)
    val eliminados = mutableListOf<String>()
    // Todas las peticiones de eliminación, aceptadas o no, en orden
    val peticionesEliminar = mutableListOf<String>()
    var pedidosUsuarios = 0
    var pedidasUbicaciones = 0
    var pedidosVehiculos = 0
    var pedidosTramos = 0

    override suspend fun obtenerUsuarios(): ResultadoApi<List<Usuario>> { pedidosUsuarios++; return usuarios }
    override suspend fun obtenerUbicaciones(): ResultadoApi<List<Ubicacion>> { pedidasUbicaciones++; return ubicaciones }
    override suspend fun obtenerVehiculos(): ResultadoApi<List<Vehiculo>> { pedidosVehiculos++; return vehiculos }
    override suspend fun obtenerTramos(): ResultadoApi<List<Tramo>> { pedidosTramos++; return tramos }

    override suspend fun enviarUsuario(usuario: Usuario): ResultadoApi<Unit> {
        val r = respuestaEnvioUsuario(usuario)
        if (r is ResultadoApi.Exito) usuariosEnviados.add(usuario)
        return r
    }

    override suspend fun enviarVehiculo(vehiculo: Vehiculo): ResultadoApi<Unit> {
        val r = respuestaEnvioVehiculo(vehiculo)
        if (r is ResultadoApi.Exito) vehiculosEnviados.add(vehiculo)
        return r
    }

    override suspend fun enviarUbicacion(ubicacion: Ubicacion): ResultadoApi<Unit> {
        val r = respuestaEnvioUbicacion(ubicacion)
        if (r is ResultadoApi.Exito) ubicacionesEnviadas.add(ubicacion)
        return r
    }

    override suspend fun enviarTramo(tramo: Tramo): ResultadoApi<Unit> {
        val r = respuestaEnvioTramo(tramo)
        if (r is ResultadoApi.Exito) tramosEnviados.add(tramo)
        return r
    }

    private fun eliminar(clave: String): ResultadoApi<Unit> {
        peticionesEliminar.add(clave)
        val r = respuestaEliminar(clave)
        if (r is ResultadoApi.Exito) eliminados.add(clave)
        return r
    }

    override suspend fun eliminarVehiculo(id: Int) = eliminar("vehiculo:$id")
    override suspend fun eliminarUbicacion(id: Int) = eliminar("ubicacion:$id")
    override suspend fun eliminarTramo(id: Int) = eliminar("tramo:$id")

    override suspend fun enviarTraslado(traslado: Traslado): ResultadoApi<Unit> {
        val r = respuestaEnvio(traslado)
        if (r is ResultadoApi.Exito) enviados.add(traslado)
        return r
    }
}

// Repositorio listo para probar, con los datos de ejemplo de la app y dos técnicos con su jefe.
fun repositorioDePrueba(persistencia: PersistenciaEnMemoria = persistenciaDePrueba()) = RepositorioDatos(persistencia)

fun persistenciaDePrueba() = PersistenciaEnMemoria(
    usuarios = listOf(
        Usuario(2, "Jefa Uno", "jefe1@teqruta.cl", Rol.JEFE_SERVICIO, true, "", ""),
        Usuario(4, "Tecnico Uno", "tecnico1@teqruta.cl", Rol.TECNICO, true, "", "", jefeId = 2)
    ),
    vehiculos = DatosIniciales.vehiculos(),
    ubicaciones = DatosIniciales.ubicaciones(),
    tramos = DatosIniciales.tramos()
)
