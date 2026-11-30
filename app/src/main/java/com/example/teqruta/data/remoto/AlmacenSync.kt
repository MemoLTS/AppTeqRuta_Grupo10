package com.example.teqruta.data.remoto

import android.content.Context

// Memoria de la sincronización: qué traslados (y en qué estado) ya recibió el servidor y cuándo
// fue la última vez que se sincronizó. Es una interfaz para poder usar una versión en memoria en
// las pruebas. Si esta memoria se pierde no se pierde ningún dato: el servidor trata el envío
// como idempotente, así que a lo sumo se reenvían traslados que ya tenía.
interface AlmacenSync {
    fun enviados(): Set<String>
    fun marcarEnviado(clave: String)
    fun ultimaSincronizacionMs(): Long?
    fun guardarUltimaSincronizacion(ms: Long)
}

// Versión real: guarda la memoria de sincronización en SharedPreferences.
class AlmacenSyncPrefs(context: Context) : AlmacenSync {
    private val prefs = context.applicationContext.getSharedPreferences("teqruta_sync", Context.MODE_PRIVATE)

    override fun enviados(): Set<String> = HashSet(prefs.getStringSet(CLAVE_ENVIADOS, emptySet()) ?: emptySet())

    override fun marcarEnviado(clave: String) {
        // Siempre se escribe una copia: el conjunto que entrega SharedPreferences no se debe modificar.
        val nuevo = HashSet(enviados())
        nuevo.add(clave)
        prefs.edit().putStringSet(CLAVE_ENVIADOS, nuevo).apply()
    }

    override fun ultimaSincronizacionMs(): Long? =
        if (prefs.contains(CLAVE_ULTIMA)) prefs.getLong(CLAVE_ULTIMA, 0L) else null

    override fun guardarUltimaSincronizacion(ms: Long) {
        prefs.edit().putLong(CLAVE_ULTIMA, ms).apply()
    }

    private companion object {
        const val CLAVE_ENVIADOS = "enviados"
        const val CLAVE_ULTIMA = "ultima_sincronizacion_ms"
    }
}
