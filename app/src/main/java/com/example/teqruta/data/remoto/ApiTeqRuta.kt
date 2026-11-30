package com.example.teqruta.data.remoto

import com.example.teqruta.model.Tramo
import com.example.teqruta.model.Traslado
import com.example.teqruta.model.Ubicacion
import com.example.teqruta.model.Usuario
import com.example.teqruta.model.Vehiculo

// Operaciones que la app necesita del servidor. Es una interfaz para poder reemplazarla por una
// versión falsa en las pruebas. El contrato completo (rutas, JSON, códigos) está en docs/API_REST.md.
interface ApiTeqRuta {
    suspend fun obtenerUsuarios(): ResultadoApi<List<Usuario>>
    suspend fun obtenerUbicaciones(): ResultadoApi<List<Ubicacion>>
    suspend fun obtenerVehiculos(): ResultadoApi<List<Vehiculo>>
    suspend fun obtenerTramos(): ResultadoApi<List<Tramo>>

    // Crean o actualizan (idempotente, por id) un usuario o un vehículo en el servidor, para que los
    // registros que el administrador crea o edita en la app lleguen al servidor y a los demás teléfonos.
    suspend fun enviarUsuario(usuario: Usuario): ResultadoApi<Unit>
    suspend fun enviarVehiculo(vehiculo: Vehiculo): ResultadoApi<Unit>

    // Ubicaciones y tramos también viajan en ambos sentidos: lo que el administrador crea o edita en la app
    // llega al servidor (si no, la siguiente recepción lo sobrescribiría con la versión del servidor).
    suspend fun enviarUbicacion(ubicacion: Ubicacion): ResultadoApi<Unit>
    suspend fun enviarTramo(tramo: Tramo): ResultadoApi<Unit>

    // Eliminan un registro en el servidor (DELETE). Un 404 significa que el servidor ya no lo tenía.
    suspend fun eliminarVehiculo(id: Int): ResultadoApi<Unit>
    suspend fun eliminarUbicacion(id: Int): ResultadoApi<Unit>
    suspend fun eliminarTramo(id: Int): ResultadoApi<Unit>

    // Crea o actualiza el traslado en el servidor (idempotente): enviar dos veces el mismo
    // traslado deja un solo registro.
    suspend fun enviarTraslado(traslado: Traslado): ResultadoApi<Unit>
}
