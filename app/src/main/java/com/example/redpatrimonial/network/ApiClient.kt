package com.example.redpatrimonial.network

import android.content.Context
import com.example.redpatrimonial.BuildConfig
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

/**
 * Crea los clientes Retrofit de los tres microservicios.
 * - Un solo OkHttpClient compartido (reutiliza conexiones) con AuthInterceptor para el token.
 * - Las URLs vienen de BuildConfig (app/build.gradle.kts): emulador en debug, host configurado en release.
 * - En debug se registran las peticiones en Logcat (etiqueta "okhttp.OkHttpClient"), ocultando el token.
 * Uso: ApiClient.obtener(context).recintos.create(RecintosApi::class.java)
 */
class ApiClient private constructor(tokenStore: TokenStore) {

    private val http: OkHttpClient = OkHttpClient.Builder()
        .addInterceptor(AuthInterceptor(tokenStore::token))
        .apply {
            if (BuildConfig.DEBUG) {
                addInterceptor(HttpLoggingInterceptor().apply {
                    level = HttpLoggingInterceptor.Level.BODY
                    redactHeader("Authorization")
                })
            }
        }
        // Tiempos cortos: si el backend no está, la app sigue con los datos de Room sin esperar mucho
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    val recintos: Retrofit = crear(BuildConfig.URL_RECINTOS)
    val usuarios: Retrofit = crear(BuildConfig.URL_USUARIOS)
    val rutas: Retrofit = crear(BuildConfig.URL_RUTAS)

    private fun crear(urlBase: String): Retrofit = Retrofit.Builder()
        .baseUrl(urlBase)
        .client(http)
        .addConverterFactory(GsonConverterFactory.create())
        .build()

    companion object {
        @Volatile
        private var INSTANCE: ApiClient? = null

        fun obtener(context: Context): ApiClient {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: ApiClient(TokenStore.obtener(context)).also { INSTANCE = it }
            }
        }
    }
}
