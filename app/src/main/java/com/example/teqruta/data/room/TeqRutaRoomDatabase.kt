package com.example.teqruta.data.room

import androidx.room.Database
import androidx.room.RoomDatabase

// Base de datos Room (SQLite) de la app. exportSchema = true: en cada compilación Room escribe el esquema SQL
// (tablas, índices y claves foráneas) como JSON en app/schemas/, listo para versionarlo en GitHub y para migraciones.
@Database(
    entities = [
        UsuarioEntidad::class, VehiculoEntidad::class, UbicacionEntidad::class,
        TramoEntidad::class, TrasladoEntidad::class, BoletaEntidad::class
    ],
    version = 5,
    exportSchema = true
)
abstract class TeqRutaRoomDatabase : RoomDatabase() {
    abstract fun usuarios(): UsuarioDao
    abstract fun vehiculos(): VehiculoDao
    abstract fun ubicaciones(): UbicacionDao
    abstract fun tramos(): TramoDao
    abstract fun traslados(): TrasladoDao
    abstract fun boletas(): BoletaDao
}
