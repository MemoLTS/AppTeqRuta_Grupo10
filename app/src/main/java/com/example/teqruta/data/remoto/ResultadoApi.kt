package com.example.teqruta.data.remoto

// Qué salió mal al hablar con el servidor. Permite a la app decidir qué hacer sin leer textos:
// por ejemplo, SIN_CONEXION no es un error "grave" (los datos siguen guardados en el teléfono).
enum class TipoErrorApi {
    SIN_CONEXION,        // no hay red, el servidor no responde o se acabó el tiempo
    NO_AUTORIZADO,       // 401 / 403: falta el token o no es válido
    ERROR_CLIENTE,       // otro 4xx: el servidor rechazó lo enviado (por ejemplo 422)
    ERROR_SERVIDOR,      // 5xx
    RESPUESTA_INVALIDA   // el servidor respondió 2xx pero con un JSON que la app no entiende
}

// Resultado de una llamada REST. Las funciones de la API nunca lanzan excepciones por problemas
// de red: siempre retornan Exito o Error, y el llamador decide qué mostrar.
sealed class ResultadoApi<out T> {
    data class Exito<T>(val valor: T) : ResultadoApi<T>()
    data class Error(
        val tipo: TipoErrorApi,
        val mensaje: String,
        val codigoHttp: Int? = null
    ) : ResultadoApi<Nothing>()
}
