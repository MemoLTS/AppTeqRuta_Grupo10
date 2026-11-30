package com.example.teqruta.data

import com.example.teqruta.model.Tramo
import com.example.teqruta.model.Traslado
import com.example.teqruta.model.Ubicacion
import com.example.teqruta.model.Usuario
import com.example.teqruta.model.Vehiculo

// Lo que RepositorioDatos necesita de un almacenamiento. BaseDatos (SQLite) lo implementa en la
// app; en las pruebas unitarias se usa una versión en memoria, así el repositorio y la
// sincronización se prueban en la JVM sin un dispositivo Android.
interface Persistencia {
    fun leerUsuarios(): List<Usuario>
    fun leerVehiculos(): List<Vehiculo>
    fun leerUbicaciones(): List<Ubicacion>
    fun leerTramos(): List<Tramo>
    fun leerTraslados(): List<Traslado>

    fun guardarUsuario(u: Usuario)
    fun guardarVehiculo(v: Vehiculo)
    fun guardarUbicacion(u: Ubicacion)
    fun guardarTramo(t: Tramo)
    fun guardarTraslado(t: Traslado)

    // Eliminan un registro por id. La base rechaza (excepción) borrar algo que otros registros referencian.
    fun eliminarVehiculo(id: Int)
    fun eliminarUbicacion(id: Int)
    fun eliminarTramo(id: Int)
}
