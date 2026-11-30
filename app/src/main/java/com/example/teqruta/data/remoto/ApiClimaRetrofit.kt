package com.example.teqruta.data.remoto

import com.example.teqruta.model.Clima
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import org.json.JSONException
import org.json.JSONObject
import retrofit2.Retrofit

// Consume Open-Meteo con Retrofit. Las URL se pueden cambiar (las pruebas apuntan a un servidor local).
class ApiClimaRetrofit(
    private val urlGeocodificacion: String = "https://geocoding-api.open-meteo.com/v1/search",
    private val urlPronostico: String = "https://api.open-meteo.com/v1/forecast",
    timeoutMs: Long = 8_000
) : ApiClima {

    private val servicio: ClimaRetrofitService by lazy {
        val cliente = OkHttpClient.Builder()
            .connectTimeout(timeoutMs, TimeUnit.MILLISECONDS)
            .readTimeout(timeoutMs, TimeUnit.MILLISECONDS)
            .build()
        // La base no se usa (cada llamada trae su @Url completa), pero Retrofit exige una
        Retrofit.Builder().baseUrl("https://api.open-meteo.com/").client(cliente).build()
            .create(ClimaRetrofitService::class.java)
    }

    override suspend fun obtenerClima(ciudad: String): ResultadoApi<Clima> = withContext(Dispatchers.IO) {
        if (ciudad.isBlank()) {
            return@withContext ResultadoApi.Error(TipoErrorApi.ERROR_CLIENTE, "Falta la ciudad")
        }
        try {
            val geo = servicio.geocodificar(urlGeocodificacion, ciudad.trim())
            if (!geo.isSuccessful) return@withContext errorHttp(geo.code())
            val resultados = JSONObject(geo.body()?.string().orEmpty()).optJSONArray("results")
            if (resultados == null || resultados.length() == 0) {
                return@withContext ResultadoApi.Error(TipoErrorApi.ERROR_CLIENTE, "No se encontró la ciudad $ciudad", 404)
            }
            val lugar = resultados.getJSONObject(0)

            val pron = servicio.pronostico(urlPronostico, lugar.getDouble("latitude"), lugar.getDouble("longitude"))
            if (!pron.isSuccessful) return@withContext errorHttp(pron.code())
            val actual = JSONObject(pron.body()?.string().orEmpty()).getJSONObject("current")
            ResultadoApi.Exito(
                Clima(
                    ciudad = lugar.optString("name", ciudad),
                    temperaturaC = actual.getDouble("temperature_2m"),
                    vientoKmh = actual.getDouble("wind_speed_10m"),
                    codigo = actual.getInt("weather_code")
                )
            )
        } catch (e: IOException) {
            ResultadoApi.Error(TipoErrorApi.SIN_CONEXION, "Sin conexión con el servicio de clima")
        } catch (e: JSONException) {
            ResultadoApi.Error(TipoErrorApi.RESPUESTA_INVALIDA, "Respuesta del clima inválida")
        } catch (e: IllegalArgumentException) {
            ResultadoApi.Error(TipoErrorApi.RESPUESTA_INVALIDA, "URL del servicio de clima inválida")
        }
    }

    private fun errorHttp(codigo: Int): ResultadoApi.Error = ResultadoApi.Error(
        if (codigo in 400..499) TipoErrorApi.ERROR_CLIENTE else TipoErrorApi.ERROR_SERVIDOR,
        "El servicio de clima respondió $codigo",
        codigo
    )
}
