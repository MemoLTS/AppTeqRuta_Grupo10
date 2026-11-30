package com.example.teqruta.data.remoto

import com.example.teqruta.model.EstadoTraslado
import com.example.teqruta.model.Rol
import com.example.teqruta.model.TipoUbicacion
import com.example.teqruta.model.TipoVehiculo
import com.example.teqruta.model.Tramo
import com.example.teqruta.model.Ubicacion
import com.example.teqruta.model.Traslado
import com.example.teqruta.model.Usuario
import com.example.teqruta.model.Vehiculo
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import java.net.ServerSocket
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

// Pruebas del cliente REST contra MockWebServer (OkHttp) en la JVM de la prueba: no necesitan internet ni servidor externo.
class ApiTeqRutaRetrofitTest {

    private data class Peticion(val metodo: String, val ruta: String, val autorizacion: String?, val tipoContenido: String?, val cuerpo: String)

    private lateinit var servidor: MockWebServer
    private val peticiones = mutableListOf<Peticion>()
    private var codigo = 200
    private var respuesta = "[]"

    @Before
    fun iniciar() {
        servidor = MockWebServer()
        servidor.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                peticiones.add(
                    Peticion(
                        request.method ?: "", request.path?.substringBefore('?') ?: "",
                        request.getHeader("Authorization"),
                        request.getHeader("Content-Type"),
                        request.body.readUtf8()
                    )
                )
                val bytes = respuesta.toByteArray(Charsets.UTF_8)
                val response = MockResponse().setResponseCode(codigo)
                    .addHeader("Content-Type", "application/json; charset=utf-8")
                if (bytes.isNotEmpty()) {
                    response.setBody(respuesta)
                }
                return response
            }
        }
        servidor.start()
    }

    @After
    fun detener() {
        servidor.shutdown()
    }

    // La URL base se escribe a propósito sin "/" final: el cliente debe normalizarla
    private fun api(token: String = "") =
        ApiTeqRutaRetrofit(ConfiguracionApi(servidor.url("/api/v1").toString().removeSuffix("/"), token, 2_000, 2_000))

    private val traslado = Traslado(
        id = 7, tecnicoId = 4, patente = "BCDF12", origenId = 1, destinoId = 3, inicioMs = 1_000,
        finMs = 5_000, distanciaKm = 125.0, estado = EstadoTraslado.PENDIENTE_VALIDACION
    )

    @Test
    fun `obtener vehiculos hace GET a la ruta correcta y lee la lista`() = runBlocking {
        respuesta = """[{"id":1,"usuarioId":4,"patente":"BCDF12","descripcion":"Camión","tipo":"EMPRESA","costoCombustiblePorKmClp":90.5,"costoTransportePorKmClp":150.5}]"""
        val r = api().obtenerVehiculos()
        assertTrue(r is ResultadoApi.Exito)
        val v = (r as ResultadoApi.Exito).valor.single()
        assertEquals("BCDF12", v.patente)
        assertEquals(TipoVehiculo.EMPRESA, v.tipo)
        assertEquals(4, v.usuarioId)
        assertEquals(90.5, v.costoCombustiblePorKmClp, 0.0)
        assertEquals(150.5, v.costoTransportePorKmClp, 0.0)
        assertEquals("GET", peticiones.single().metodo)
        assertEquals("/api/v1/vehiculos", peticiones.single().ruta)
    }

    @Test
    fun `obtener usuarios hace GET a usuarios y lee la lista`() = runBlocking {
        respuesta = """[{"id":4,"nombre":"Tecnico Uno","correo":"t1@teqruta.cl","rol":"TECNICO","jefeId":2,"salt":"s","hashClave":"h"}]"""
        val r = api().obtenerUsuarios() as ResultadoApi.Exito
        val u = r.valor.single()
        assertEquals(Rol.TECNICO, u.rol)
        assertEquals(2, u.jefeId)
        assertEquals("h", u.hashClave)
        assertEquals("GET", peticiones.single().metodo)
        assertEquals("/api/v1/usuarios", peticiones.single().ruta)
    }

    @Test
    fun `un usuario invalido en la lista es respuesta invalida`() = runBlocking {
        respuesta = """[{"id":4,"nombre":"Tecnico Uno","correo":"sin-arroba","rol":"TECNICO"}]"""
        assertEquals(TipoErrorApi.RESPUESTA_INVALIDA, (api().obtenerUsuarios() as ResultadoApi.Error).tipo)
    }

    @Test
    fun `enviar un usuario hace PUT idempotente a usuarios por id`() = runBlocking {
        val u = Usuario(4, "Tecnico Uno", "t1@teqruta.cl", Rol.TECNICO, true, "salt", "hash", jefeId = 2)
        assertTrue(api().enviarUsuario(u) is ResultadoApi.Exito)

        val p = peticiones.single()
        assertEquals("PUT", p.metodo)
        assertEquals("/api/v1/usuarios/4", p.ruta)
        assertTrue(p.tipoContenido!!.startsWith("application/json"))
        val json = JSONObject(p.cuerpo)
        assertEquals("TECNICO", json.getString("rol"))
        assertEquals(2, json.getInt("jefeId"))
        assertEquals("hash", json.getString("hashClave"))
    }

    @Test
    fun `enviar un vehiculo hace PUT a vehiculos por id con sus costos y su usuario`() = runBlocking {
        val v = Vehiculo(1, 4, "BCDF12", "Camión", TipoVehiculo.EMPRESA, 90.0, 150.0)
        assertTrue(api().enviarVehiculo(v) is ResultadoApi.Exito)

        val p = peticiones.single()
        assertEquals("PUT", p.metodo)
        assertEquals("/api/v1/vehiculos/1", p.ruta)
        val json = JSONObject(p.cuerpo)
        assertEquals(4, json.getInt("usuarioId"))
        assertEquals(90.0, json.getDouble("costoCombustiblePorKmClp"), 0.0)
        assertEquals(150.0, json.getDouble("costoTransportePorKmClp"), 0.0)
    }

    @Test
    fun `el servidor puede rechazar un vehiculo con 422 y su mensaje se muestra`() = runBlocking {
        codigo = 422
        respuesta = """{"mensaje":"El combustible no puede superar al transporte"}"""
        val e = api().enviarVehiculo(Vehiculo(1, 4, "BCDF12", "x", TipoVehiculo.EMPRESA, 90.0, 150.0)) as ResultadoApi.Error
        assertEquals(TipoErrorApi.ERROR_CLIENTE, e.tipo)
        assertEquals("El combustible no puede superar al transporte", e.mensaje)
    }

    @Test
    fun `obtener ubicaciones y tramos usan sus rutas`() = runBlocking {
        api().obtenerUbicaciones()
        api().obtenerTramos()
        assertEquals(listOf("/api/v1/ubicaciones", "/api/v1/tramos"), peticiones.map { it.ruta })
    }

    @Test
    fun `envia el token como Bearer cuando esta configurado`() = runBlocking {
        api(token = "abc123").obtenerTramos()
        assertEquals("Bearer abc123", peticiones.single().autorizacion)
    }

    @Test
    fun `no envia Authorization si no hay token`() = runBlocking {
        api().obtenerTramos()
        assertNull(peticiones.single().autorizacion)
    }

    @Test
    fun `enviar un traslado hace PUT idempotente con el JSON del contrato`() = runBlocking {
        codigo = 200
        respuesta = """{"ok":true}"""
        val r = api().enviarTraslado(traslado)
        assertTrue(r is ResultadoApi.Exito)

        val p = peticiones.single()
        assertEquals("PUT", p.metodo)
        assertEquals("/api/v1/tecnicos/4/traslados/7", p.ruta)
        assertTrue(p.tipoContenido!!.startsWith("application/json"))
        val json = JSONObject(p.cuerpo)
        assertEquals(7, json.getInt("idLocal"))
        assertEquals("PENDIENTE_VALIDACION", json.getString("estado"))
        assertEquals(125.0, json.getDouble("distanciaKm"), 0.0)
    }

    @Test
    fun `una respuesta 204 sin cuerpo cuenta como exito`() = runBlocking {
        codigo = 204
        respuesta = ""
        assertTrue(api().enviarTraslado(traslado) is ResultadoApi.Exito)
    }

    @Test
    fun `401 se informa como no autorizado`() = runBlocking {
        codigo = 401
        respuesta = """{"mensaje":"Token vencido"}"""
        val e = api().obtenerVehiculos() as ResultadoApi.Error
        assertEquals(TipoErrorApi.NO_AUTORIZADO, e.tipo)
        assertEquals(401, e.codigoHttp)
        assertEquals("Token vencido", e.mensaje)
    }

    @Test
    fun `403 tambien es no autorizado`() = runBlocking {
        codigo = 403
        respuesta = ""
        assertEquals(TipoErrorApi.NO_AUTORIZADO, (api().obtenerVehiculos() as ResultadoApi.Error).tipo)
    }

    @Test
    fun `422 es error de cliente y muestra el mensaje del servidor`() = runBlocking {
        codigo = 422
        respuesta = """{"mensaje":"La patente no existe"}"""
        val e = api().enviarTraslado(traslado) as ResultadoApi.Error
        assertEquals(TipoErrorApi.ERROR_CLIENTE, e.tipo)
        assertEquals("La patente no existe", e.mensaje)
    }

    @Test
    fun `500 es error del servidor con mensaje generico si no hay detalle`() = runBlocking {
        codigo = 500
        respuesta = "<html>Internal Server Error</html>"
        val e = api().obtenerVehiculos() as ResultadoApi.Error
        assertEquals(TipoErrorApi.ERROR_SERVIDOR, e.tipo)
        assertEquals(500, e.codigoHttp)
        assertTrue(e.mensaje.contains("500"))
    }

    @Test
    fun `un JSON invalido con codigo 200 es respuesta invalida`() = runBlocking {
        respuesta = "esto no es json"
        assertEquals(TipoErrorApi.RESPUESTA_INVALIDA, (api().obtenerVehiculos() as ResultadoApi.Error).tipo)
    }

    @Test
    fun `un vehiculo con combustible mayor al transporte es respuesta invalida`() = runBlocking {
        respuesta = """[{"id":1,"usuarioId":4,"patente":"BCDF12","descripcion":"x","tipo":"EMPRESA","costoCombustiblePorKmClp":200,"costoTransportePorKmClp":150}]"""
        assertEquals(TipoErrorApi.RESPUESTA_INVALIDA, (api().obtenerVehiculos() as ResultadoApi.Error).tipo)
    }

    @Test
    fun `un enum desconocido es respuesta invalida y no cierra la app`() = runBlocking {
        respuesta = """[{"id":1,"usuarioId":4,"patente":"BCDF12","descripcion":"x","tipo":"BICICLETA","costoCombustiblePorKmClp":1,"costoTransportePorKmClp":2}]"""
        assertEquals(TipoErrorApi.RESPUESTA_INVALIDA, (api().obtenerVehiculos() as ResultadoApi.Error).tipo)
    }

    @Test
    fun `sin servidor escuchando se informa como sin conexion`() = runBlocking {
        val puerto = ServerSocket(0).use { it.localPort }
        val api = ApiTeqRutaRetrofit(ConfiguracionApi("http://127.0.0.1:$puerto/api/v1", "", 1_000, 1_000))
        assertEquals(TipoErrorApi.SIN_CONEXION, (api.obtenerVehiculos() as ResultadoApi.Error).tipo)
        assertEquals(TipoErrorApi.SIN_CONEXION, (api.enviarTraslado(traslado) as ResultadoApi.Error).tipo)
    }

    @Test
    fun `una URL mal escrita no lanza excepcion`() = runBlocking {
        val api = ApiTeqRutaRetrofit(ConfiguracionApi("esto-no-es-una-url", "", 1_000, 1_000))
        assertTrue(api.obtenerVehiculos() is ResultadoApi.Error)
    }

    @Test
    fun `la URL base se normaliza con y sin barra final`() {
        assertEquals("http://x/api/", ConfiguracionApi("http://x/api").urlBaseNormalizada)
        assertEquals("http://x/api/", ConfiguracionApi("http://x/api/").urlBaseNormalizada)
    }

    @Test
    fun `eliminar hace DELETE a la ruta de cada recurso`() = runBlocking {
        codigo = 204; respuesta = ""
        assertTrue(api().eliminarVehiculo(3) is ResultadoApi.Exito)
        assertTrue(api().eliminarUbicacion(5) is ResultadoApi.Exito)
        assertTrue(api().eliminarTramo(7) is ResultadoApi.Exito)
        assertEquals(listOf("DELETE", "DELETE", "DELETE"), peticiones.map { it.metodo })
        assertEquals(listOf("/api/v1/vehiculos/3", "/api/v1/ubicaciones/5", "/api/v1/tramos/7"), peticiones.map { it.ruta })
    }

    @Test
    fun `eliminar algo que no existe devuelve 404 como error de cliente`() = runBlocking {
        codigo = 404; respuesta = """{"mensaje":"No existe"}"""
        val e = api().eliminarTramo(99) as ResultadoApi.Error
        assertEquals(404, e.codigoHttp)
        assertEquals(TipoErrorApi.ERROR_CLIENTE, e.tipo)
    }

    @Test
    fun `enviar una ubicacion y un tramo hace PUT por id con su JSON`() = runBlocking {
        val u = Ubicacion(5, "Terminal Chillán", "Chillán", "Av. Argentina 1", TipoUbicacion.CLIENTE, true)
        assertTrue(api().enviarUbicacion(u) is ResultadoApi.Exito)
        assertTrue(api().enviarTramo(Tramo(7, 1, 5, 112.5, 3_000, true)) is ResultadoApi.Exito)
        assertEquals("/api/v1/ubicaciones/5", peticiones[0].ruta)
        assertEquals("PUT", peticiones[0].metodo)
        assertEquals("Chillán", JSONObject(peticiones[0].cuerpo).getString("ciudad"))
        assertEquals("/api/v1/tramos/7", peticiones[1].ruta)
        assertEquals(112.5, JSONObject(peticiones[1].cuerpo).getDouble("distanciaKm"), 0.0)
    }

    @Test
    fun `cada microservicio usa su propia URL base`() = runBlocking {
        val otro = MockWebServer()
        val rutasOtro = mutableListOf<String>()
        otro.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                rutasOtro.add(request.path?.substringBefore('?') ?: "")
                return MockResponse().setResponseCode(200).setBody("[]")
            }
        }
        otro.start()
        try {
            val api = ApiTeqRutaRetrofit(
                ConfiguracionApi(
                    urlBase = servidor.url("/api/v1").toString().removeSuffix("/"), token = "",
                    urlTraslados = otro.url("/api/v1").toString().removeSuffix("/")
                )
            )
            api.obtenerVehiculos()
            api.obtenerTramos()
            assertEquals(listOf("/api/v1/vehiculos"), peticiones.map { it.ruta })
            assertEquals(listOf("/api/v1/tramos"), rutasOtro)
        } finally {
            otro.shutdown()
        }
    }
}
