package com.example.teqruta.data.remoto

import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

// Simula Open-Meteo con MockWebServer: dos rutas (geocodificación y pronóstico), sin internet.
class ApiClimaRetrofitTest {
    private lateinit var servidor: MockWebServer
    private val rutas = mutableListOf<String>()
    private var geo = """{"results":[{"name":"Chillán","latitude":-36.6,"longitude":-72.1}]}"""
    private var pronostico = """{"current":{"temperature_2m":21.4,"weather_code":61,"wind_speed_10m":9.0}}"""
    private var codigoPronostico = 200

    @Before fun iniciar() {
        servidor = MockWebServer()
        servidor.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path ?: ""
                rutas.add(path)
                return when {
                    path.startsWith("/geo") -> MockResponse().setResponseCode(200).setBody(geo)
                    path.startsWith("/forecast") -> MockResponse().setResponseCode(codigoPronostico).setBody(pronostico)
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }
        servidor.start()
    }

    @After fun detener() = servidor.shutdown()

    private fun api(): ApiClimaRetrofit {
        val base = servidor.url("/").toString().removeSuffix("/")
        return ApiClimaRetrofit("$base/geo", "$base/forecast", timeoutMs = 2_000)
    }

    @Test
    fun `busca la ciudad y luego pide el clima con sus coordenadas`() = runBlocking {
        val r = api().obtenerClima("Chillán") as ResultadoApi.Exito
        assertEquals("Chillán", r.valor.ciudad)
        assertEquals(21.4, r.valor.temperaturaC, 0.0)
        assertEquals(61, r.valor.codigo)
        assertTrue(rutas[0].startsWith("/geo?"))
        assertTrue(rutas[1].contains("latitude=-36.6"))
        assertTrue(rutas[1].contains("current=temperature_2m"))
    }

    @Test
    fun `una ciudad que no existe es error de cliente`() = runBlocking {
        geo = """{"generationtime_ms":0.5}"""
        val e = api().obtenerClima("Zzzz") as ResultadoApi.Error
        assertEquals(TipoErrorApi.ERROR_CLIENTE, e.tipo)
        assertEquals(1, rutas.size)
    }

    @Test
    fun `un error del pronostico se informa`() = runBlocking {
        codigoPronostico = 500
        val e = api().obtenerClima("Chillán") as ResultadoApi.Error
        assertEquals(TipoErrorApi.ERROR_SERVIDOR, e.tipo)
    }

    @Test
    fun `un JSON invalido es respuesta invalida`() = runBlocking {
        pronostico = "no es json"
        assertEquals(TipoErrorApi.RESPUESTA_INVALIDA, (api().obtenerClima("Chillán") as ResultadoApi.Error).tipo)
    }

    @Test
    fun `una ciudad en blanco no llama a internet`() = runBlocking {
        assertEquals(TipoErrorApi.ERROR_CLIENTE, (api().obtenerClima(" ") as ResultadoApi.Error).tipo)
        assertTrue(rutas.isEmpty())
    }

    @Test
    fun `sin servidor se informa sin conexion`() = runBlocking {
        // Apuntar a un puerto cerrado o apagar el servidor previamente
        servidor.shutdown()
        val base = servidor.url("/").toString().removeSuffix("/")
        val api = ApiClimaRetrofit("$base/geo", "$base/forecast", 1_000)
        assertEquals(TipoErrorApi.SIN_CONEXION, (api.obtenerClima("Chillán") as ResultadoApi.Error).tipo)
    }
}
