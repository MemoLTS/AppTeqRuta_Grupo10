package com.example.teqruta.data.room

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

// Tablas de la base SQLite que genera Room. Son entidades de persistencia, separadas de los modelos del dominio
// (model/): BaseDatos convierte entre unas y otras, así el resto de la app no conoce Room.
// Los enums se guardan como texto (su nombre) y las claves foráneas están activas.

@Entity(
    tableName = "usuarios",
    foreignKeys = [ForeignKey(entity = UsuarioEntidad::class, parentColumns = ["id"], childColumns = ["jefe_id"])],
    indices = [Index("correo", unique = true), Index("jefe_id")]
)
data class UsuarioEntidad(
    @PrimaryKey val id: Int,
    val nombre: String,
    val correo: String,
    val rol: String,
    val activo: Boolean,
    val salt: String,
    @ColumnInfo(name = "hash_clave") val hashClave: String,
    @ColumnInfo(name = "jefe_id") val jefeId: Int?
)

@Entity(
    tableName = "vehiculos",
    foreignKeys = [
        ForeignKey(entity = UsuarioEntidad::class, parentColumns = ["id"], childColumns = ["usuario_id"]),
        ForeignKey(entity = UsuarioEntidad::class, parentColumns = ["id"], childColumns = ["ultimo_usuario_id"])
    ],
    indices = [Index("patente", unique = true), Index("usuario_id"), Index("ultimo_usuario_id")]
)
data class VehiculoEntidad(
    @PrimaryKey val id: Int,
    @ColumnInfo(name = "usuario_id") val usuarioId: Int,
    val patente: String,
    val descripcion: String,
    val tipo: String,
    @ColumnInfo(name = "costo_combustible_por_km_clp") val costoCombustiblePorKmClp: Double,
    @ColumnInfo(name = "costo_por_km_clp") val costoTransportePorKmClp: Double,
    val activo: Boolean,
    @ColumnInfo(name = "costo_extra_por_kg_clp", defaultValue = "0") val costoExtraPorKgClp: Double,
    @ColumnInfo(name = "ultimo_usuario_id") val ultimoUsuarioId: Int?
)

@Entity(tableName = "ubicaciones")
data class UbicacionEntidad(
    @PrimaryKey val id: Int,
    val nombre: String,
    val ciudad: String,
    val direccion: String,
    val tipo: String,
    val activa: Boolean
)

@Entity(
    tableName = "tramos",
    foreignKeys = [
        ForeignKey(entity = UbicacionEntidad::class, parentColumns = ["id"], childColumns = ["origen_id"]),
        ForeignKey(entity = UbicacionEntidad::class, parentColumns = ["id"], childColumns = ["destino_id"])
    ],
    indices = [Index("origen_id"), Index("destino_id")]
)
data class TramoEntidad(
    @PrimaryKey val id: Int,
    @ColumnInfo(name = "origen_id") val origenId: Int,
    @ColumnInfo(name = "destino_id") val destinoId: Int,
    @ColumnInfo(name = "distancia_km") val distanciaKm: Double,
    @ColumnInfo(name = "peaje_clp") val peajeClp: Int,
    val activo: Boolean
)

@Entity(
    tableName = "traslados",
    foreignKeys = [
        ForeignKey(entity = UsuarioEntidad::class, parentColumns = ["id"], childColumns = ["tecnico_id"]),
        ForeignKey(entity = VehiculoEntidad::class, parentColumns = ["patente"], childColumns = ["patente"]),
        ForeignKey(entity = UbicacionEntidad::class, parentColumns = ["id"], childColumns = ["origen_id"]),
        ForeignKey(entity = UbicacionEntidad::class, parentColumns = ["id"], childColumns = ["destino_id"])
    ],
    indices = [Index("tecnico_id"), Index("patente"), Index("origen_id"), Index("destino_id")]
)
data class TrasladoEntidad(
    @PrimaryKey val id: Int,
    @ColumnInfo(name = "tecnico_id") val tecnicoId: Int,
    val patente: String,
    @ColumnInfo(name = "origen_id") val origenId: Int,
    @ColumnInfo(name = "destino_id") val destinoId: Int,
    @ColumnInfo(name = "inicio_ms") val inicioMs: Long,
    @ColumnInfo(name = "fin_ms") val finMs: Long?,
    @ColumnInfo(name = "distancia_km") val distanciaKm: Double?,
    @ColumnInfo(name = "gasto_vehiculo_clp") val gastoVehiculoClp: Int?,
    val estado: String,
    @ColumnInfo(name = "validado_por_id") val validadoPorId: Int?,
    @ColumnInfo(name = "resuelto_ms") val resueltoMs: Long?,
    @ColumnInfo(name = "motivo_rechazo") val motivoRechazo: String?,
    // Cálculo de costo guardado con el traslado (auditable); todo null mientras no se finaliza
    @ColumnInfo(name = "calc_distancia_oficial_km") val calcDistanciaOficialKm: Double?,
    @ColumnInfo(name = "calc_costo_por_km_clp") val calcCostoPorKmClp: Double?,
    @ColumnInfo(name = "calc_costo_distancia_clp") val calcCostoDistanciaClp: Int?,
    @ColumnInfo(name = "calc_peaje_clp") val calcPeajeClp: Int?,
    @ColumnInfo(name = "calc_costo_total_clp") val calcCostoTotalClp: Int?,
    @ColumnInfo(name = "calc_desviacion_pct") val calcDesviacionPct: Double?,
    @ColumnInfo(name = "calc_hay_desviacion") val calcHayDesviacion: Boolean?,
    @ColumnInfo(name = "calc_ms") val calcMs: Long?
)

// Boleta de pago emitida desde el cotizador. Guarda una copia de los datos del momento y no tiene claves foráneas a
// propósito: la boleta es un comprobante y debe sobrevivir aunque el vehículo o el usuario cambien.
@Entity(tableName = "boletas", indices = [Index("numero", unique = true), Index("emisor_id")])
data class BoletaEntidad(
    @PrimaryKey val id: Int,
    val numero: String,
    @ColumnInfo(name = "emitida_ms") val emitidaMs: Long,
    @ColumnInfo(name = "emisor_id") val emisorId: Int,
    @ColumnInfo(name = "emisor_nombre") val emisorNombre: String,
    val patente: String,
    @ColumnInfo(name = "vehiculo_descripcion") val vehiculoDescripcion: String,
    @ColumnInfo(name = "conductor_nombre") val conductorNombre: String?,
    val kilometros: Double,
    @ColumnInfo(name = "peso_kg") val pesoKg: Double,
    @ColumnInfo(name = "costo_combustible_clp") val costoCombustibleClp: Int,
    @ColumnInfo(name = "costo_peso_clp") val costoPesoClp: Int,
    @ColumnInfo(name = "subtotal_clp") val subtotalClp: Int,
    @ColumnInfo(name = "pago_conductor_clp") val pagoConductorClp: Int,
    @ColumnInfo(name = "total_clp") val totalClp: Int
)
