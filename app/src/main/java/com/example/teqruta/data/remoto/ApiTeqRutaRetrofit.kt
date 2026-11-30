package com.example.teqruta.data.remoto

import com.example.teqruta.model.Tramo
import com.example.teqruta.model.Traslado
import com.example.teqruta.model.Ubicacion
import com.example.teqruta.model.Usuario
import com.example.teqruta.model.Vehiculo
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.ResponseBody
import org.json.JSONException
import retrofit2.Response
import retrofit2.Retrofit

// Cliente REST de los microservicios TeqRuta, hecho con Retrofit + OkHttp. Cada microservicio tiene su
// RetrofitService (UsuariosRetrofitService y TrasladosRetrofitService). Esta clase implementa ApiTeqRuta,
// la interfaz que usa el sincronizador, así el resto de la app no sabe que existe Retrofit.
// Nunca lanza excepciones por red: las traduce a ResultadoApi.Error (ver TipoErrorApi).
class ApiTeqRutaRetrofit(private val config: ConfiguracionApi) : ApiTeqRuta {

    // OkHttp agrega a cada petición el token Bearer y los tiempos de espera configurados
    private val clienteHttp: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(config.timeoutConexionMs.toLong(), TimeUnit.MILLISECONDS)
            .readTimeout(config.timeoutLecturaMs.toLong(), TimeUnit.MILLISECONDS)
            .writeTimeout(config.timeoutLecturaMs.toLong(), TimeUnit.MILLISECONDS)
            .addInterceptor { cadena ->
                val peticion = cadena.request().newBuilder().header("Accept", "application/json").apply {
                    if (config.token.isNotBlank()) header("Authorization", "Bearer ${config.token}")
                }.build()
                cadena.proceed(peticion)
            }
            .build()
    }

    private fun retrofit(url: String): Retrofit =
        Retrofit.Builder().baseUrl(url).client(clienteHttp).build()

    // Se crean al primer uso: si la URL configurada es inválida el error se informa como ResultadoApi.Error
    private val usuariosApi: UsuariosRetrofitService by lazy {
        retrofit(config.urlBaseNormalizada).create(UsuariosRetrofitService::class.java)
    }
    private val trasladosApi: TrasladosRetrofitService by lazy {
        retrofit(config.urlTrasladosNormalizada).create(TrasladosRetrofitService::class.java)
    }

    private fun cuerpo(json: String): RequestBody = json.toRequestBody("application/json; charset=utf-8".toMediaType())

    // ---------- Usuarios y vehículos (microservicio 1) ----------

    override suspend fun obtenerUsuarios(): ResultadoApi<List<Usuario>> =
        solicitar({ usuariosApi.usuarios() }) { MapeoJson.listaDeJson(it, MapeoJson::usuarioDeJson) }

    override suspend fun enviarUsuario(usuario: Usuario): ResultadoApi<Unit> =
        solicitar({ usuariosApi.guardarUsuario(usuario.id, cuerpo(MapeoJson.usuarioAJson(usuario).toString())) }) { Unit }

    override suspend fun obtenerVehiculos(): ResultadoApi<List<Vehiculo>> =
        solicitar({ usuariosApi.vehiculos() }) { MapeoJson.listaDeJson(it, MapeoJson::vehiculoDeJson) }

    override suspend fun enviarVehiculo(vehiculo: Vehiculo): ResultadoApi<Unit> =
        solicitar({ usuariosApi.guardarVehiculo(vehiculo.id, cuerpo(MapeoJson.vehiculoAJson(vehiculo).toString())) }) { Unit }

    override suspend fun eliminarVehiculo(id: Int): ResultadoApi<Unit> =
        solicitar({ usuariosApi.eliminarVehiculo(id) }) { Unit }

    // ---------- Ubicaciones, tramos y traslados (microservicio 2) ----------

    override suspend fun obtenerUbicaciones(): ResultadoApi<List<Ubicacion>> =
        solicitar({ trasladosApi.ubicaciones() }) { MapeoJson.listaDeJson(it, MapeoJson::ubicacionDeJson) }

    override suspend fun enviarUbicacion(ubicacion: Ubicacion): ResultadoApi<Unit> =
        solicitar({ trasladosApi.guardarUbicacion(ubicacion.id, cuerpo(MapeoJson.ubicacionAJson(ubicacion).toString())) }) { Unit }

    override suspend fun eliminarUbicacion(id: Int): ResultadoApi<Unit> =
        solicitar({ trasladosApi.eliminarUbicacion(id) }) { Unit }

    override suspend fun obtenerTramos(): ResultadoApi<List<Tramo>> =
        solicitar({ trasladosApi.tramos() }) { MapeoJson.listaDeJson(it, MapeoJson::tramoDeJson) }

    override suspend fun enviarTramo(tramo: Tramo): ResultadoApi<Unit> =
        solicitar({ trasladosApi.guardarTramo(tramo.id, cuerpo(MapeoJson.tramoAJson(tramo).toString())) }) { Unit }

    override suspend fun eliminarTramo(id: Int): ResultadoApi<Unit> =
        solicitar({ trasladosApi.eliminarTramo(id) }) { Unit }

    override suspend fun enviarTraslado(traslado: Traslado): ResultadoApi<Unit> =
        solicitar({
            trasladosApi.guardarTraslado(traslado.tecnicoId, traslado.id, cuerpo(MapeoJson.trasladoAJson(traslado).toString()))
        }) { Unit }

    // ---------- Común ----------

    private suspend fun <T> solicitar(
        llamada: suspend () -> Response<ResponseBody>,
        convertir: (String) -> T
    ): ResultadoApi<T> = withContext(Dispatchers.IO) {
        try {
            val respuesta = llamada()
            if (respuesta.isSuccessful) {
                ResultadoApi.Exito(convertir(respuesta.body()?.string() ?: ""))
            } else {
                clasificarError(respuesta.code(), respuesta.errorBody()?.string() ?: "")
            }
        } catch (e: IOException) {
            // UnknownHost, ConnectException, SocketTimeout, etc.
            ResultadoApi.Error(TipoErrorApi.SIN_CONEXION, "No se pudo conectar con el servidor")
        } catch (e: JSONException) {
            ResultadoApi.Error(TipoErrorApi.RESPUESTA_INVALIDA, "Respuesta del servidor no válida")
        } catch (e: IllegalArgumentException) {
            // Un enum desconocido (por ejemplo un tipo de vehículo nuevo) o una URL base inválida
            ResultadoApi.Error(TipoErrorApi.RESPUESTA_INVALIDA, "Respuesta del servidor no válida")
        }
    }

    private fun clasificarError(codigo: Int, cuerpo: String): ResultadoApi.Error {
        val detalle = mensajeDeError(cuerpo)
        return when (codigo) {
            401, 403 -> ResultadoApi.Error(TipoErrorApi.NO_AUTORIZADO, detalle ?: "Sin autorización", codigo)
            in 400..499 -> ResultadoApi.Error(TipoErrorApi.ERROR_CLIENTE, detalle ?: "Solicitud rechazada ($codigo)", codigo)
            else -> ResultadoApi.Error(TipoErrorApi.ERROR_SERVIDOR, detalle ?: "Error del servidor ($codigo)", codigo)
        }
    }

    // Si el servidor responde {"mensaje": "..."} se muestra ese texto; si no, un texto genérico.
    private fun mensajeDeError(cuerpo: String): String? = try {
        org.json.JSONObject(cuerpo).optString("mensaje").takeIf { it.isNotBlank() }
    } catch (e: JSONException) {
        null
    }
}
