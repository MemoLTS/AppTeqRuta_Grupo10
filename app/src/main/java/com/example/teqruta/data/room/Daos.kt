package com.example.teqruta.data.room

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update

// Acceso a las tablas con SQL de Room. "guardar" actualiza la fila si existe y, si no, la inserta (en una
// transacción). No se usa @Upsert ni REPLACE a propósito: @Upsert ignora en silencio las violaciones UNIQUE
// (correo, patente) y REPLACE borraría y recrearía la fila con las claves foráneas activas. Así cualquier
// violación (UNIQUE o clave foránea) lanza SQLiteConstraintException y los DELETE también si algo referencia la fila.

@Dao
abstract class UsuarioDao {
    @Query("SELECT * FROM usuarios ORDER BY id") abstract fun todos(): List<UsuarioEntidad>
    @Query("SELECT COUNT(*) FROM usuarios") abstract fun contar(): Int
    @Insert abstract fun insertar(e: UsuarioEntidad)
    @Update abstract fun actualizar(e: UsuarioEntidad): Int
    @Transaction open fun guardar(e: UsuarioEntidad) { if (actualizar(e) == 0) insertar(e) }
}

@Dao
abstract class VehiculoDao {
    @Query("SELECT * FROM vehiculos ORDER BY id") abstract fun todos(): List<VehiculoEntidad>
    @Query("DELETE FROM vehiculos WHERE id = :id") abstract fun eliminar(id: Int)
    @Insert abstract fun insertar(e: VehiculoEntidad)
    @Update abstract fun actualizar(e: VehiculoEntidad): Int
    @Transaction open fun guardar(e: VehiculoEntidad) { if (actualizar(e) == 0) insertar(e) }
}

@Dao
abstract class UbicacionDao {
    @Query("SELECT * FROM ubicaciones ORDER BY id") abstract fun todas(): List<UbicacionEntidad>
    @Query("DELETE FROM ubicaciones WHERE id = :id") abstract fun eliminar(id: Int)
    @Insert abstract fun insertar(e: UbicacionEntidad)
    @Update abstract fun actualizar(e: UbicacionEntidad): Int
    @Transaction open fun guardar(e: UbicacionEntidad) { if (actualizar(e) == 0) insertar(e) }
}

@Dao
abstract class TramoDao {
    @Query("SELECT * FROM tramos ORDER BY id") abstract fun todos(): List<TramoEntidad>
    @Query("DELETE FROM tramos WHERE id = :id") abstract fun eliminar(id: Int)
    @Insert abstract fun insertar(e: TramoEntidad)
    @Update abstract fun actualizar(e: TramoEntidad): Int
    @Transaction open fun guardar(e: TramoEntidad) { if (actualizar(e) == 0) insertar(e) }
}

@Dao
abstract class TrasladoDao {
    @Query("SELECT * FROM traslados ORDER BY id") abstract fun todos(): List<TrasladoEntidad>
    @Insert abstract fun insertar(e: TrasladoEntidad)
    @Update abstract fun actualizar(e: TrasladoEntidad): Int
    @Transaction open fun guardar(e: TrasladoEntidad) { if (actualizar(e) == 0) insertar(e) }
}

@Dao
abstract class BoletaDao {
    @Query("SELECT * FROM boletas ORDER BY id") abstract fun todas(): List<BoletaEntidad>
    // Solo inserta: el número es único y una boleta ya emitida no se modifica
    @Insert abstract fun insertar(e: BoletaEntidad)
}
