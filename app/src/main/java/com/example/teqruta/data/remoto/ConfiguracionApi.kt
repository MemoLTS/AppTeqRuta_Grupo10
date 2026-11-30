package com.example.teqruta.data.remoto

// Datos para conectarse a los microservicios. Las URLs y el token vienen de BuildConfig (ver
// app/build.gradle.kts), así no quedan escritos en el código ni cambian entre emulador y producción.
//  - urlBase: microservicio de usuarios y vehículos (puerto 8081 por defecto)
//  - urlTraslados: microservicio de traslados y catálogos (ubicaciones y tramos; puerto 8082 por defecto)
// Si solo se entrega urlBase, ambos usan la misma dirección (un solo servidor).
data class ConfiguracionApi(
    val urlBase: String,
    val token: String = "",
    val timeoutConexionMs: Int = 10_000,
    val timeoutLecturaMs: Int = 15_000,
    val urlTraslados: String = urlBase
) {
    // Siempre terminan en "/" para poder concatenar rutas relativas ("vehiculos") sin dobles barras.
    val urlBaseNormalizada: String = conBarra(urlBase)
    val urlTrasladosNormalizada: String = conBarra(urlTraslados)

    private fun conBarra(url: String) = if (url.endsWith("/")) url else "$url/"
}
