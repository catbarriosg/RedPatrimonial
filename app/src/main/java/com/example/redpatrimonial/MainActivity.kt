package com.example.redpatrimonial

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import coil.Coil
import coil.ImageLoader
import coil.util.DebugLogger
import okhttp3.OkHttpClient
import com.example.redpatrimonial.navigation.AppNavigation
import com.example.redpatrimonial.ui.theme.RedPatrimonialTheme
import com.example.redpatrimonial.util.AvisosNovedades

/**
 * Única Activity de la app. Con Jetpack Compose no se necesita una Activity por pantalla:
 * todas las pantallas son funciones @Composable y la navegación las cambia dentro de esta Activity.
 */
class MainActivity : ComponentActivity() {

    // CU-07: pide el permiso de notificaciones. Si se niega, la app funciona igual pero sin avisos.
    private val pedirPermisoNotificaciones =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    /**
     * Punto de entrada de la app.
     * - enableEdgeToEdge(): la app dibuja detrás de la barra de estado y de la barra de gestos.
     * - Crea el canal de notificaciones y, en Android 13 o superior, pide el permiso para mostrarlas.
     * - setContent { }: define la interfaz con Compose.
     * - RedPatrimonialTheme aplica los colores y tipografía del proyecto a todo lo que está adentro.
     * - AppNavigation() contiene el NavHost con todas las pantallas.
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        configurarImagenes()
        AvisosNovedades.crearCanal(this)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            pedirPermisoNotificaciones.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        setContent {
            RedPatrimonialTheme {
                AppNavigation()
            }
        }
    }

    /**
     * Cargador de imágenes de Coil para la galería (CU-03).
     * Wikimedia Commons rechaza las descargas con un User-Agent genérico (el de OkHttp),
     * por eso cada petición identifica a la app. En debug, Coil registra en Logcat por qué falla una imagen.
     */
    private fun configurarImagenes() {
        val http = OkHttpClient.Builder()
            .addInterceptor { cadena ->
                cadena.proceed(
                    cadena.request().newBuilder()
                        .header("User-Agent", "RedPatrimonial-Android/${BuildConfig.VERSION_NAME} (proyecto academico DSY1105)")
                        .build()
                )
            }
            .build()
        Coil.setImageLoader(
            ImageLoader.Builder(this)
                .okHttpClient(http)
                .apply { if (BuildConfig.DEBUG) logger(DebugLogger()) }
                .build()
        )
    }
}
