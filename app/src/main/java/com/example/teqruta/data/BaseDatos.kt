package com.example.teqruta.data

import android.content.Context
import androidx.room.Room
import com.example.teqruta.data.room.BoletaEntidad
import com.example.teqruta.data.room.TeqRutaRoomDatabase
import com.example.teqruta.data.room.TramoEntidad
import com.example.teqruta.data.room.TrasladoEntidad
import com.example.teqruta.data.room.UbicacionEntidad
import com.example.teqruta.data.room.UsuarioEntidad
import com.example.teqruta.data.room.VehiculoEntidad
import com.example.teqruta.model.Boleta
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

// Persistencia local de la app con Room sobre SQLite. Implementa Persistencia, así RepositorioDatos y el resto
// de la app no cambian: esta clase solo convierte entre los modelos del dominio y las entidades de Room.
//
// - Los datos sobreviven al cierre de la app (archivo "teqruta_room.db").
// - Las claves foráneas de las entidades están activas: no se puede guardar un traslado con una patente que no exista.
// - La primera vez que se abre (tabla de usuarios vacía) se carga con los datos de ejemplo de DatosIniciales.
// - Las operaciones son de pocas filas y se hacen en el hilo principal (allowMainThreadQueries); al crecer conviene
//   moverlas a corrutinas con Dispatchers.IO.
class BaseDatos(private val bd: TeqRutaRoomDatabase) : Persistencia {

    companion object {
        const val NOMBRE = "teqruta_room.db"

        // Base real, en un archivo del teléfono
        fun crear(context: Context): BaseDatos {
            // Borra la base SQLite de las versiones anteriores (sin Room): tenía otros datos de ejemplo
            // y habría usuarios con correos antiguos que ya no existen.
            context.applicationContext.deleteDatabase("teqruta.db")
            return BaseDatos(
                Room.databaseBuilder(context.applicationContext, TeqRutaRoomDatabase::class.java, NOMBRE)
                    .allowMainThreadQueries()
                    // Mientras la app está en desarrollo, si cambia el esquema se recrea la base (se recargan los datos de ejemplo)
                    .fallbackToDestructiveMigration()
                    .build()
            )
        }

        // Base en memoria para pruebas instrumentadas: desaparece al cerrarla
        fun enMemoria(context: Context): BaseDatos = BaseDatos(
            Room.inMemoryDatabaseBuilder(context.applicationContext, TeqRutaRoomDatabase::class.java)
                .allowMainThreadQueries()
                .build()
        )
    }

    init {
        cargarDatosDeEjemploSiEstaVacia()
    }

    // Todo en una transacción: o se carga completo o no se carga nada. Orden según las claves foráneas.
    private fun cargarDatosDeEjemploSiEstaVacia() {
        if (bd.usuarios().contar() > 0) return
        bd.runInTransaction {
            DatosIniciales.ubicaciones().forEach { guardarUbicacion(it) }
            DatosIniciales.usuarios().forEach { guardarUsuario(it) }
            DatosIniciales.vehiculos().forEach { guardarVehiculo(it) }
            DatosIniciales.tramos().forEach { guardarTramo(it) }
        }
    }

    fun close() = bd.close()

    // ---------- Lectura ----------

    override fun leerUsuarios(): List<Usuario> = bd.usuarios().todos().map {
        Usuario(it.id, it.nombre, it.correo, Rol.valueOf(it.rol), it.activo, it.salt, it.hashClave, it.jefeId)
    }

    override fun leerVehiculos(): List<Vehiculo> = bd.vehiculos().todos().map {
        Vehiculo(
            id = it.id, usuarioId = it.usuarioId, patente = it.patente, descripcion = it.descripcion,
            tipo = TipoVehiculo.valueOf(it.tipo), costoCombustiblePorKmClp = it.costoCombustiblePorKmClp,
            costoTransportePorKmClp = it.costoTransportePorKmClp, activo = it.activo,
            costoExtraPorKgClp = it.costoExtraPorKgClp, ultimoUsuarioId = it.ultimoUsuarioId
        )
    }

    override fun leerUbicaciones(): List<Ubicacion> = bd.ubicaciones().todas().map {
        Ubicacion(it.id, it.nombre, it.ciudad, it.direccion, TipoUbicacion.valueOf(it.tipo), it.activa)
    }

    override fun leerTramos(): List<Tramo> = bd.tramos().todos().map {
        Tramo(it.id, it.origenId, it.destinoId, it.distanciaKm, it.peajeClp, it.activo)
    }

    override fun leerTraslados(): List<Traslado> = bd.traslados().todos().map { e ->
        val calculo = if (e.calcCostoTotalClp == null) null else CalculoCosto(
            distanciaOficialKm = e.calcDistanciaOficialKm ?: 0.0,
            distanciaDeclaradaKm = e.distanciaKm ?: 0.0,
            costoPorKmClp = e.calcCostoPorKmClp ?: 0.0,
            costoDistanciaClp = e.calcCostoDistanciaClp ?: 0,
            peajeClp = e.calcPeajeClp ?: 0,
            costoTotalClp = e.calcCostoTotalClp,
            desviacionPct = e.calcDesviacionPct ?: 0.0,
            hayDesviacion = e.calcHayDesviacion == true,
            calculadoMs = e.calcMs ?: 0L
        )
        Traslado(
            id = e.id, tecnicoId = e.tecnicoId, patente = e.patente, origenId = e.origenId, destinoId = e.destinoId,
            inicioMs = e.inicioMs, finMs = e.finMs, distanciaKm = e.distanciaKm, gastoVehiculoClp = e.gastoVehiculoClp,
            estado = EstadoTraslado.valueOf(e.estado), calculo = calculo, validadoPorId = e.validadoPorId,
            resueltoMs = e.resueltoMs, motivoRechazo = e.motivoRechazo
        )
    }

    override fun leerBoletas(): List<Boleta> = bd.boletas().todas().map {
        Boleta(
            id = it.id, numero = it.numero, emitidaMs = it.emitidaMs, emisorId = it.emisorId,
            emisorNombre = it.emisorNombre, patente = it.patente, vehiculoDescripcion = it.vehiculoDescripcion,
            conductorNombre = it.conductorNombre, kilometros = it.kilometros, pesoKg = it.pesoKg,
            costoCombustibleClp = it.costoCombustibleClp, costoPesoClp = it.costoPesoClp, subtotalClp = it.subtotalClp,
            pagoConductorClp = it.pagoConductorClp, totalClp = it.totalClp
        )
    }

    // ---------- Escritura (insertar o actualizar por id) ----------

    override fun guardarUsuario(u: Usuario) = bd.usuarios().guardar(
        UsuarioEntidad(u.id, u.nombre, u.correo, u.rol.name, u.activo, u.salt, u.hashClave, u.jefeId)
    )

    override fun guardarVehiculo(v: Vehiculo) = bd.vehiculos().guardar(
        VehiculoEntidad(
            v.id, v.usuarioId, v.patente, v.descripcion, v.tipo.name,
            v.costoCombustiblePorKmClp, v.costoTransportePorKmClp, v.activo,
            v.costoExtraPorKgClp, v.ultimoUsuarioId
        )
    )

    override fun guardarUbicacion(u: Ubicacion) = bd.ubicaciones().guardar(
        UbicacionEntidad(u.id, u.nombre, u.ciudad, u.direccion, u.tipo.name, u.activa)
    )

    override fun guardarTramo(t: Tramo) = bd.tramos().guardar(
        TramoEntidad(t.id, t.origenId, t.destinoId, t.distanciaKm, t.peajeClp, t.activo)
    )

    override fun guardarTraslado(t: Traslado) {
        val c = t.calculo
        bd.traslados().guardar(
            TrasladoEntidad(
                id = t.id, tecnicoId = t.tecnicoId, patente = t.patente, origenId = t.origenId, destinoId = t.destinoId,
                inicioMs = t.inicioMs, finMs = t.finMs, distanciaKm = t.distanciaKm, gastoVehiculoClp = t.gastoVehiculoClp,
                estado = t.estado.name, validadoPorId = t.validadoPorId, resueltoMs = t.resueltoMs,
                motivoRechazo = t.motivoRechazo,
                calcDistanciaOficialKm = c?.distanciaOficialKm, calcCostoPorKmClp = c?.costoPorKmClp,
                calcCostoDistanciaClp = c?.costoDistanciaClp, calcPeajeClp = c?.peajeClp,
                calcCostoTotalClp = c?.costoTotalClp, calcDesviacionPct = c?.desviacionPct,
                calcHayDesviacion = c?.hayDesviacion, calcMs = c?.calculadoMs
            )
        )
    }

    override fun guardarBoleta(b: Boleta) = bd.boletas().insertar(
        BoletaEntidad(
            b.id, b.numero, b.emitidaMs, b.emisorId, b.emisorNombre, b.patente, b.vehiculoDescripcion,
            b.conductorNombre, b.kilometros, b.pesoKg, b.costoCombustibleClp, b.costoPesoClp, b.subtotalClp,
            b.pagoConductorClp, b.totalClp
        )
    )

    // ---------- Eliminación (por id) ----------
    // Room lanza SQLiteConstraintException si otros registros referencian la fila.

    override fun eliminarVehiculo(id: Int) = bd.vehiculos().eliminar(id)
    override fun eliminarUbicacion(id: Int) = bd.ubicaciones().eliminar(id)
    override fun eliminarTramo(id: Int) = bd.tramos().eliminar(id)
}
