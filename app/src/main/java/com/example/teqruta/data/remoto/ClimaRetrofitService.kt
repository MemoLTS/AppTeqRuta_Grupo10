package com.example.teqruta.data.remoto

import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Query
import retrofit2.http.Url

// RetrofitService de la API EXTERNA Open-Meteo (https://open-meteo.com, gratis y sin API key).
// Usa @Url porque son dos servidores distintos (geocodificación y pronóstico) y la dirección completa la
// arma ApiClimaRetrofit. Es independiente de los microservicios TeqRuta: no usa su token ni su URL base.
interface ClimaRetrofitService {
    // Busca las coordenadas de una ciudad
    @GET
    suspend fun geocodificar(
        @Url url: String,
        @Query("name") nombre: String,
        @Query("count") cantidad: Int = 1,
        @Query("language") idioma: String = "es"
    ): Response<ResponseBody>

    // Clima actual para unas coordenadas
    @GET
    suspend fun pronostico(
        @Url url: String,
        @Query("latitude") latitud: Double,
        @Query("longitude") longitud: Double,
        @Query("current") campos: String = "temperature_2m,weather_code,wind_speed_10m"
    ): Response<ResponseBody>
}
