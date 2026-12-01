package com.example.redpatrimonial.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.redpatrimonial.MainActivity
import com.example.redpatrimonial.R
import com.example.redpatrimonial.database.DatabaseProvider
import com.example.redpatrimonial.model.AperturaEspecial
import com.example.redpatrimonial.model.Evento

/**
 * CU-07 Recibir notificaciones de novedades (prioridad Deseable, simulado).
 * No hay servicio push (Firebase Cloud Messaging): la notificación se genera en el teléfono cuando la app
 * sincroniza con el backend y encuentra un evento o una apertura especial NUEVA de un recinto que el
 * usuario tiene en favoritos (relación R-08: "existen usuarios con el recinto en favoritos y notificaciones activas").
 * "Notificaciones activas" = el usuario concedió el permiso POST_NOTIFICATIONS (Android 13+).
 */
class AvisosNovedades(context: Context) {

    private val app = context.applicationContext
    private val baseDatos = DatabaseProvider.obtenerBaseDatos(app)

    /** Lo llama EventoRepository con los eventos que no estaban en la caché antes de sincronizar. */
    suspend fun eventosNuevos(eventos: List<Evento>) {
        val favoritos = baseDatos.favoritoDao().favoritoIdsRecintos().toSet()
        val nombres = nombresRecintos()
        eventos.filter { it.visible && it.idRecinto in favoritos }.forEach { evento ->
            mostrar(
                id = ID_EVENTO + evento.id,
                titulo = "Nuevo evento en ${nombres[evento.idRecinto] ?: "un recinto favorito"}",
                texto = "${evento.titulo} · ${evento.fecha} ${evento.hora}"
            )
        }
    }

    /** Lo llama RecintoRepository con las aperturas especiales que no estaban guardadas. */
    suspend fun aperturasNuevas(idRecinto: Int, aperturas: List<AperturaEspecial>) {
        if (idRecinto !in baseDatos.favoritoDao().favoritoIdsRecintos()) return
        val nombre = nombresRecintos()[idRecinto] ?: "Un recinto favorito"
        aperturas.forEach { apertura ->
            mostrar(
                id = ID_APERTURA + apertura.id,
                titulo = "$nombre abre de forma especial",
                texto = "${apertura.fecha} de ${apertura.horaInicio} a ${apertura.horaFin} · ${apertura.motivo}"
            )
        }
    }

    private suspend fun nombresRecintos(): Map<Int, String> =
        baseDatos.recintoDao().recintoListarTodosUnaVez().associate { it.id to it.nombre }

    private fun mostrar(id: Int, titulo: String, texto: String) {
        if (!puedeNotificar(app)) return
        crearCanal(app)
        // Al tocar la notificación se abre la app
        val abrirApp = PendingIntent.getActivity(
            app, 0,
            Intent(app, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notificacion = NotificationCompat.Builder(app, CANAL)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(titulo)
            .setContentText(texto)
            .setStyle(NotificationCompat.BigTextStyle().bigText(texto))
            .setContentIntent(abrirApp)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        // El permiso ya se revisó en puedeNotificar; el catch cubre si el usuario lo quita justo ahora
        runCatching { NotificationManagerCompat.from(app).notify(id, notificacion) }
    }

    companion object {
        const val CANAL = "novedades_favoritos"
        private const val ID_EVENTO = 10_000
        private const val ID_APERTURA = 20_000

        /** Notificaciones activas: permiso concedido (Android 13+) y no desactivadas en los ajustes. */
        fun puedeNotificar(context: Context): Boolean {
            val permiso = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            return permiso && NotificationManagerCompat.from(context).areNotificationsEnabled()
        }

        /** Android 8+ exige un canal; crearlo varias veces no tiene efecto. */
        fun crearCanal(context: Context) {
            val canal = NotificationChannel(CANAL, "Novedades de favoritos", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Eventos y aperturas especiales de los recintos que guardaste en favoritos"
            }
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(canal)
        }
    }
}
