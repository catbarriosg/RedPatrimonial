package com.example.redpatrimonial.util

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.os.Looper
import androidx.core.content.ContextCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Posición del usuario. esReal = false significa que es la ubicación por defecto (Plaza de Armas),
 * porque no hay permiso, el GPS está apagado o aún no llega la primera lectura.
 */
data class Ubicacion(
    val latitud: Double,
    val longitud: Double,
    val esReal: Boolean
)

/**
 * Ubicación GPS del usuario con FusedLocationProviderClient (Google Play services).
 * - ubicacion es un StateFlow: el mapa y la lista de eventos se actualizan solos cuando el usuario se mueve.
 * - Sin permiso o sin GPS se queda en la Plaza de Armas, así la app funciona igual (por ejemplo, en un emulador).
 * - iniciar() lo llama el mapa cuando hay permiso; detener() al salir del mapa para no gastar batería.
 *   La última posición conocida se conserva para las demás pantallas.
 * Es un object (una sola instancia para toda la app), como DatabaseProvider.
 */
object UbicacionProvider {

    val PLAZA_DE_ARMAS = Ubicacion(
        CalculadoraTiempos.LATITUD_SIMULADA,
        CalculadoraTiempos.LONGITUD_SIMULADA,
        esReal = false
    )

    private val _ubicacion = MutableStateFlow(PLAZA_DE_ARMAS)
    val ubicacion: StateFlow<Ubicacion> = _ubicacion.asStateFlow()

    private var cliente: FusedLocationProviderClient? = null

    // Cada lectura nueva del GPS actualiza el StateFlow
    private val callback = object : LocationCallback() {
        override fun onLocationResult(resultado: LocationResult) {
            resultado.lastLocation?.let { _ubicacion.value = Ubicacion(it.latitude, it.longitude, esReal = true) }
        }
    }

    /** Posición actual (real o la de la Plaza de Armas). */
    fun actual(): Ubicacion = _ubicacion.value

    fun tienePermiso(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    /**
     * Empieza a recibir la ubicación cada ~10 segundos. Si no hay permiso no hace nada.
     * Usa alta precisión (GPS) porque solo corre mientras el mapa está abierto; la de bajo consumo
     * depende de la ubicación por red, que no siempre existe (por ejemplo, en el emulador).
     * La anotación SuppressLint es porque el permiso ya se revisó con tienePermiso().
     */
    @SuppressLint("MissingPermission")
    fun iniciar(context: Context) {
        if (!tienePermiso(context) || cliente != null) return
        val nuevo = LocationServices.getFusedLocationProviderClient(context.applicationContext)
        cliente = nuevo
        // Última posición conocida: aparece de inmediato mientras llega la primera lectura
        nuevo.lastLocation.addOnSuccessListener { ultima ->
            if (ultima != null && !_ubicacion.value.esReal) {
                _ubicacion.value = Ubicacion(ultima.latitude, ultima.longitude, esReal = true)
            }
        }
        val pedido = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 10_000L)
            .setMinUpdateIntervalMillis(5_000L)
            .build()
        runCatching { nuevo.requestLocationUpdates(pedido, callback, Looper.getMainLooper()) }
            .onFailure { cliente = null }
    }

    /** Deja de pedir ubicaciones; se conserva la última conocida. */
    fun detener() {
        cliente?.removeLocationUpdates(callback)
        cliente = null
    }
}
