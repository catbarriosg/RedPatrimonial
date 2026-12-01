package com.example.redpatrimonial.repository

import android.content.Context
import com.example.redpatrimonial.dao.UsuarioDao
import com.example.redpatrimonial.database.DatabaseProvider
import com.example.redpatrimonial.model.Rol
import com.example.redpatrimonial.model.Usuario
import com.example.redpatrimonial.network.ApiClient
import com.example.redpatrimonial.network.TokenStore
import com.example.redpatrimonial.network.api.UsuariosApi
import com.example.redpatrimonial.network.dto.LoginApiDto
import com.example.redpatrimonial.network.dto.aSesionGuardada
import com.example.redpatrimonial.network.dto.aUsuario
import com.example.redpatrimonial.network.mensajeParaUsuario
import kotlinx.coroutines.flow.Flow
import retrofit2.HttpException
import java.io.IOException

/**
 * Resultado del intento de login, para que la pantalla muestre el mensaje correcto.
 */
sealed interface ResultadoLogin {
    /** soloLectura = true: se entró sin conexión (usuario demo de Room), sin token para guardar cambios. */
    data class Exito(val usuario: Usuario, val soloLectura: Boolean) : ResultadoLogin
    data object CredencialesInvalidas : ResultadoLogin
    data class Error(val mensaje: String) : ResultadoLogin
}

/**
 * Repositorio de usuarios: login contra ms-usuarios y sesión guardada con TokenStore.
 */
class UsuarioRepository(
    private val usuarioDao: UsuarioDao,
    private val api: UsuariosApi,
    private val tokenStore: TokenStore
) {
    /**
     * CU-15: inicia sesión en ms-usuarios.
     * - Correcto: guarda token y datos en DataStore (la sesión sobrevive al cerrar la app).
     * - 401: credenciales inválidas.
     * - Sin conexión: si es un usuario demo de Room entra en modo solo lectura (sin token, no se guarda).
     * Limpia el correo antes de buscar: trim() quita espacios y lowercase() lo pasa a minúsculas.
     */
    suspend fun iniciarSesion(mail: String, pass: String): ResultadoLogin {
        val correo = mail.trim().lowercase()
        return try {
            val respuesta = api.login(LoginApiDto(correo, pass))
            // La institución del docente no viene en el login; se toma de los datos locales si existen
            val local = usuarioDao.usuarioObtenerPorMail(correo)
            val sesion = respuesta.aSesionGuardada(institucion = local?.institucion.orEmpty())
            val usuario = sesion.aUsuario() ?: return ResultadoLogin.Error("El rol ${sesion.rol} no existe en la app.")
            tokenStore.guardar(sesion)
            ResultadoLogin.Exito(usuario, soloLectura = false)
        } catch (e: HttpException) {
            if (e.code() == 401) ResultadoLogin.CredencialesInvalidas else ResultadoLogin.Error(e.mensajeParaUsuario())
        } catch (e: IOException) {
            val local = usuarioDao.usuarioValidar(correo, pass)
            if (local != null) {
                ResultadoLogin.Exito(local, soloLectura = true)
            } else {
                ResultadoLogin.Error(e.mensajeParaUsuario())
            }
        }
    }

    /** Sesión guardada en el teléfono (al abrir la app), o null si no hay. */
    suspend fun sesionGuardada(): Usuario? = tokenStore.cargar()?.aUsuario()

    /** Cierra la sesión: borra el token. */
    suspend fun cerrarSesion() {
        tokenStore.borrar()
    }

    /**
     * Usuarios de un rol.
     */
    fun listarPorRol(rol: Rol): Flow<List<Usuario>> {
        return usuarioDao.usuarioListarPorRol(rol)
    }

    /**
     * Todos los usuarios.
     */
    fun listar(): Flow<List<Usuario>> {
        return usuarioDao.usuarioListar()
    }

    companion object {
        /** Arma el repositorio con el DAO de Room, la API de ms-usuarios y el TokenStore. */
        fun crear(context: Context): UsuarioRepository = UsuarioRepository(
            DatabaseProvider.obtenerBaseDatos(context).usuarioDao(),
            ApiClient.obtener(context).usuarios.create(UsuariosApi::class.java),
            TokenStore.obtener(context)
        )
    }
}
