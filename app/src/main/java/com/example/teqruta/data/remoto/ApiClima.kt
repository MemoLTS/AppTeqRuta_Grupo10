package com.example.teqruta.data.remoto

import com.example.teqruta.model.Clima

// Contrato de la API externa de clima. Se separa de ApiTeqRuta a propósito: si Open-Meteo falla, la
// sincronización con nuestros microservicios y los datos locales no se ven afectados.
interface ApiClima {
    suspend fun obtenerClima(ciudad: String): ResultadoApi<Clima>
}
