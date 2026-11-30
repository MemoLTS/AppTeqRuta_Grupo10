package com.example.teqruta.data

import android.content.Context

// Eliminaciones hechas en el teléfono que el servidor todavía no conoce. Cada clave es "tipo:id"
// (por ejemplo "vehiculo:3"). La sincronización las envía (DELETE) y las va quitando de la cola. Si no hay
// red quedan guardadas, así borrar sin conexión no se pierde ni se "revive" al volver a sincronizar.
interface ColaEliminaciones {
    fun pendientes(): Set<String>
    fun agregar(clave: String)
    fun quitar(clave: String)
}

// Versión en memoria: la usan las pruebas y el repositorio cuando no se le entrega otra.
class ColaEliminacionesMemoria : ColaEliminaciones {
    private val claves = linkedSetOf<String>()
    override fun pendientes(): Set<String> = claves.toSet()
    override fun agregar(clave: String) { claves.add(clave) }
    override fun quitar(clave: String) { claves.remove(clave) }
}

// Versión real: sobrevive al cierre de la app (SharedPreferences).
class ColaEliminacionesPrefs(context: Context) : ColaEliminaciones {
    private val prefs = context.applicationContext.getSharedPreferences("teqruta_eliminaciones", Context.MODE_PRIVATE)

    override fun pendientes(): Set<String> = HashSet(prefs.getStringSet(CLAVE, emptySet()) ?: emptySet())

    override fun agregar(clave: String) {
        // Siempre se escribe una copia: el conjunto que entrega SharedPreferences no se debe modificar.
        prefs.edit().putStringSet(CLAVE, HashSet(pendientes()).apply { add(clave) }).apply()
    }

    override fun quitar(clave: String) {
        prefs.edit().putStringSet(CLAVE, HashSet(pendientes()).apply { remove(clave) }).apply()
    }

    private companion object {
        const val CLAVE = "pendientes"
    }
}
