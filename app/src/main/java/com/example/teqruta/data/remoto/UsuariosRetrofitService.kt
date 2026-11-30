package com.example.teqruta.data.remoto

import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PUT
import retrofit2.http.Path

// RetrofitService del microservicio de USUARIOS y VEHÍCULOS (puerto 8081). Retrofit convierte esta
// interfaz en llamadas HTTP: cada función es un endpoint. Se trabaja con el cuerpo en bruto
// (ResponseBody/RequestBody) y MapeoJson lo convierte a JSON y a los modelos de la app.
interface UsuariosRetrofitService {

    @GET("usuarios")
    suspend fun usuarios(): Response<ResponseBody>

    @PUT("usuarios/{id}")
    suspend fun guardarUsuario(@Path("id") id: Int, @Body cuerpo: RequestBody): Response<ResponseBody>

    @GET("vehiculos")
    suspend fun vehiculos(): Response<ResponseBody>

    @PUT("vehiculos/{id}")
    suspend fun guardarVehiculo(@Path("id") id: Int, @Body cuerpo: RequestBody): Response<ResponseBody>

    @DELETE("vehiculos/{id}")
    suspend fun eliminarVehiculo(@Path("id") id: Int): Response<ResponseBody>
}
