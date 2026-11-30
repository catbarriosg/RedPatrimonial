package com.example.redpatrimonial.viewmodel

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.redpatrimonial.model.Usuario
import com.example.redpatrimonial.repository.ResultadoLogin
import com.example.redpatrimonial.repository.UsuarioRepository
import kotlinx.coroutines.launch

/**
 * CU-15: estado y lógica de la pantalla de login. Valida las credenciales contra ms-usuarios.
 *
 * Es un AndroidViewModel: recibe la Application, que se necesita para abrir la base de datos y la red.
 * Un ViewModel sobrevive a la rotación de pantalla, así no se pierde lo escrito.
 * mail, pass, mensajeError y cargando son estados que la pantalla muestra.
 */
class LoginViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = UsuarioRepository.crear(application)

    var mail by mutableStateOf("")
    var pass by mutableStateOf("")

    // Texto del error a mostrar bajo el formulario; null si no hay error
    var mensajeError by mutableStateOf<String?>(null)
        private set
    var cargando by mutableStateOf(false)
        private set

    /**
     * Actualiza el correo cada vez que el usuario escribe.
     */
    fun cambiarMail(nuevoMail: String) {
        mail = nuevoMail
    }

    /**
     * Actualiza la contraseña cada vez que el usuario escribe.
     */
    fun cambiarPass(nuevaPass: String) {
        pass = nuevaPass
    }

    /**
     * Valida el login.
     * 1. Si falta el correo o la contraseña, muestra el error sin consultar al servidor.
     * 2. viewModelScope.launch inicia una corrutina ligada al ViewModel (se cancela si el ViewModel se destruye)
     *    y llama a la función suspend del repositorio sin bloquear la pantalla.
     * 3. Si el login es correcto, llama a onExito con el usuario y si quedó en modo solo lectura (sin conexión);
     *    la pantalla decide a dónde navegar. Así el ViewModel no necesita conocer el NavController.
     */
    fun login(onExito: (usuario: Usuario, soloLectura: Boolean) -> Unit) {
        mensajeError = null
        if (mail.isBlank() || pass.isBlank()) {
            mensajeError = "Ingresa el correo y la contraseña."
            return
        }
        cargando = true
        viewModelScope.launch {
            val resultado = repository.iniciarSesion(mail, pass)
            cargando = false
            when (resultado) {
                is ResultadoLogin.Exito -> {
                    pass = ""
                    onExito(resultado.usuario, resultado.soloLectura)
                }
                ResultadoLogin.CredencialesInvalidas ->
                    mensajeError = "Credenciales inválidas. Revisa el correo y la contraseña."
                is ResultadoLogin.Error -> mensajeError = resultado.mensaje
            }
        }
    }
}
