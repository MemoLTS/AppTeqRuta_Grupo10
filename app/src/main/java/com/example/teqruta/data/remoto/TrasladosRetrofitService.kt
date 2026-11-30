package com.example.teqruta.data.remoto

import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PUT
import retrofit2.http.Path

// RetrofitService del microservicio de TRASLADOS y CATÁLOGOS (puerto 8082): ubicaciones, tramos y traslados.
interface TrasladosRetrofitService {

    @GET("ubicaciones")
    suspend fun ubicaciones(): Response<ResponseBody>

    @PUT("ubicaciones/{id}")
    suspend fun guardarUbicacion(@Path("id") id: Int, @Body cuerpo: RequestBody): Response<ResponseBody>

    @DELETE("ubicaciones/{id}")
    suspend fun eliminarUbicacion(@Path("id") id: Int): Response<ResponseBody>

    @GET("tramos")
    suspend fun tramos(): Response<ResponseBody>

    @PUT("tramos/{id}")
    suspend fun guardarTramo(@Path("id") id: Int, @Body cuerpo: RequestBody): Response<ResponseBody>

    @DELETE("tramos/{id}")
    suspend fun eliminarTramo(@Path("id") id: Int): Response<ResponseBody>

    @PUT("tecnicos/{tecnicoId}/traslados/{idLocal}")
    suspend fun guardarTraslado(
        @Path("tecnicoId") tecnicoId: Int,
        @Path("idLocal") idLocal: Int,
        @Body cuerpo: RequestBody
    ): Response<ResponseBody>
}
