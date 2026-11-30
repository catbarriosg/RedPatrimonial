package com.example.redpatrimonial.network

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

/**
 * Datos de la sesión que se guardan en el teléfono para no pedir login cada vez que se abre la app.
 */
data class SesionGuardada(
    val id: Int,
    val nombre: String,
    val mail: String,
    val rol: String,
    val institucion: String,
    val token: String
)

// Archivo DataStore "sesion" (files/datastore/sesion.preferences_pb), excluido de los respaldos
private val Context.dataStoreSesion: DataStore<Preferences> by preferencesDataStore(name = "sesion")

/**
 * Guarda el token JWT y los datos de la sesión con DataStore.
 * - DataStore es asíncrono (funciones suspend), pero el interceptor de OkHttp necesita el token
 *   de inmediato; por eso se mantiene una copia en memoria (tokenEnMemoria) que se lee sin esperar.
 * - cargar() se llama al abrir la app para restaurar la sesión y llenar la copia en memoria.
 * Singleton igual que DatabaseProvider: una sola instancia para toda la app.
 */
class TokenStore private constructor(private val context: Context) {

    @Volatile
    private var tokenEnMemoria: String? = null

    @Volatile
    private var idEnMemoria: Int? = null

    /** Token actual o null si no hay sesión. No bloquea: lo usa AuthInterceptor. */
    fun token(): String? = tokenEnMemoria

    /** Id del usuario con sesión (con token) o null. Lo usan los repositorios al escribir en la API. */
    fun idUsuario(): Int? = idEnMemoria

    /** Lee la sesión guardada (al abrir la app). Devuelve null si no hay. */
    suspend fun cargar(): SesionGuardada? {
        val datos = context.dataStoreSesion.data.first()
        val token = datos[TOKEN] ?: return null
        val sesion = SesionGuardada(
            id = datos[ID] ?: return null,
            nombre = datos[NOMBRE].orEmpty(),
            mail = datos[MAIL].orEmpty(),
            rol = datos[ROL].orEmpty(),
            institucion = datos[INSTITUCION].orEmpty(),
            token = token
        )
        tokenEnMemoria = token
        idEnMemoria = sesion.id
        return sesion
    }

    suspend fun guardar(sesion: SesionGuardada) {
        tokenEnMemoria = sesion.token
        idEnMemoria = sesion.id
        context.dataStoreSesion.edit { datos ->
            datos[TOKEN] = sesion.token
            datos[ID] = sesion.id
            datos[NOMBRE] = sesion.nombre
            datos[MAIL] = sesion.mail
            datos[ROL] = sesion.rol
            datos[INSTITUCION] = sesion.institucion
        }
    }

    /** Cierra la sesión: borra el token de memoria y del disco. */
    suspend fun borrar() {
        tokenEnMemoria = null
        idEnMemoria = null
        context.dataStoreSesion.edit { it.clear() }
    }

    companion object {
        private val TOKEN = stringPreferencesKey("token")
        private val ID = intPreferencesKey("id")
        private val NOMBRE = stringPreferencesKey("nombre")
        private val MAIL = stringPreferencesKey("mail")
        private val ROL = stringPreferencesKey("rol")
        private val INSTITUCION = stringPreferencesKey("institucion")

        @Volatile
        private var INSTANCE: TokenStore? = null

        fun obtener(context: Context): TokenStore {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: TokenStore(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
