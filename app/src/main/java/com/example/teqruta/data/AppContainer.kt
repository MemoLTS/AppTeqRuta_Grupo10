package com.example.teqruta.data

import android.content.Context
import com.example.teqruta.BuildConfig
import com.example.teqruta.data.remoto.AlmacenSync
import com.example.teqruta.data.remoto.AlmacenSyncPrefs
import com.example.teqruta.data.remoto.ApiClima
import com.example.teqruta.data.remoto.ApiClimaRetrofit
import com.example.teqruta.data.remoto.ApiTeqRuta
import com.example.teqruta.data.remoto.ApiTeqRutaRetrofit
import com.example.teqruta.data.remoto.ConfiguracionApi
import com.example.teqruta.data.remoto.SincronizadorRest

// Contenedor sencillo de dependencias: una única base de datos y un único repositorio para toda
// la app. TeqRutaApp llama a iniciar() al arrancar. Los ViewModels reciben el repositorio como
// parámetro con este valor por defecto, así pueden probarse con otro repositorio.
// Las URL de los microservicios y el token se definen en app/build.gradle.kts (BuildConfig).
object AppContainer {
    private lateinit var baseDatos: BaseDatos
    private lateinit var almacenSync: AlmacenSync
    private lateinit var colaEliminaciones: ColaEliminaciones

    val repositorio: RepositorioDatos by lazy { RepositorioDatos(baseDatos, colaEliminaciones) }

    // Microservicios propios: usuarios-vehiculos (8081) y traslados-catalogos (8082)
    val api: ApiTeqRuta by lazy {
        ApiTeqRutaRetrofit(
            ConfiguracionApi(
                urlBase = BuildConfig.API_USUARIOS_URL,
                token = BuildConfig.API_TOKEN,
                urlTraslados = BuildConfig.API_TRASLADOS_URL
            )
        )
    }

    // API externa (Open-Meteo): independiente de los microservicios
    val apiClima: ApiClima by lazy { ApiClimaRetrofit() }

    val sincronizador: SincronizadorRest by lazy { SincronizadorRest(api, repositorio, almacenSync) }

    fun iniciar(context: Context) {
        if (!::baseDatos.isInitialized) {
            baseDatos = BaseDatos.crear(context)
            almacenSync = AlmacenSyncPrefs(context)
            colaEliminaciones = ColaEliminacionesPrefs(context)
        }
    }
}
