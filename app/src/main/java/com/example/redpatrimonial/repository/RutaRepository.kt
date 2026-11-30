package com.example.redpatrimonial.repository

import android.content.Context
import com.example.redpatrimonial.dao.RutaDao
import com.example.redpatrimonial.database.DatabaseProvider
import com.example.redpatrimonial.model.ParadaRuta
import com.example.redpatrimonial.model.Ruta
import com.example.redpatrimonial.model.TipoRuta
import com.example.redpatrimonial.network.ApiClient
import com.example.redpatrimonial.network.ErrorApp
import com.example.redpatrimonial.network.TokenStore
import com.example.redpatrimonial.network.api.RutasApi
import com.example.redpatrimonial.network.dto.ParadaEscrituraDto
import com.example.redpatrimonial.network.dto.RutaEscrituraDto
import com.example.redpatrimonial.network.dto.aEntidades
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Repositorio de rutas y paradas.
 * - Room es la caché que leen las pantallas.
 * - refrescar() trae de ms-rutas las rutas oficiales y, si hay sesión, las personalizadas del usuario.
 * - Con sesión, las rutas nuevas se crean en ms-rutas (que calcula distancias con ms-recintos).
 *   Sin sesión (visitante), se guardan solo en el teléfono con id negativo.
 */
class RutaRepository(
    private val rutaDao: RutaDao,
    private val api: RutasApi,
    // Id del usuario con sesión (con token) o null
    private val idUsuarioActual: () -> Int?
) {
    /**
     * Rutas oficiales (CU-08).
     */
    fun listarOficiales(): Flow<List<Ruta>> {
        return rutaDao.rutaListarPorTipo(TipoRuta.OFICIAL)
    }

    /**
     * Rutas creadas por los usuarios (CU-09).
     */
    fun listarPersonalizadas(): Flow<List<Ruta>> {
        return rutaDao.rutaListarPorTipo(TipoRuta.PERSONALIZADA)
    }

    /**
     * Descarga las rutas del servidor y reemplaza las del servidor en Room (las locales no se tocan).
     * Si falla la red devuelve Result.failure y se siguen mostrando las guardadas.
     * Como varias pantallas lo piden, no repite la descarga antes de un minuto salvo que cambie el usuario.
     */
    suspend fun refrescar(forzar: Boolean = false): Result<Unit> = mutex.withLock {
        val idUsuario = idUsuarioActual()
        if (!forzar && idUsuario == ultimoUsuario &&
            System.currentTimeMillis() - ultimoRefresco < INTERVALO_MINIMO_MS
        ) {
            return Result.success(Unit)
        }
        runCatching {
            val oficiales = api.listarRutas()
            val propias = if (idUsuario != null) api.listarRutas(idUsuario.toLong()) else emptyList()
            val rutas = (oficiales + propias).filter { it.id != null }.distinctBy { it.id }.map { it.aEntidades() }
            rutaDao.rutaReemplazarDelServidor(rutas.map { it.first }, rutas.flatMap { it.second })
            ultimoRefresco = System.currentTimeMillis()
            ultimoUsuario = idUsuario
        }
    }

    /**
     * Una ruta por id.
     */
    fun obtener(id: Int): Flow<Ruta?> {
        return rutaDao.rutaObtener(id)
    }

    /**
     * Paradas de una ruta en orden.
     */
    fun listarParadas(idRuta: Int): Flow<List<ParadaRuta>> {
        return rutaDao.paradaListar(idRuta)
    }

    /**
     * Todas las paradas, para armar la lista de recintos de cada ruta.
     */
    fun listarTodasLasParadas(): Flow<List<ParadaRuta>> {
        return rutaDao.paradaListarTodas()
    }

    /**
     * Guarda la ruta con sus paradas y devuelve el id de la ruta nueva.
     * - Con sesión: se crea en ms-rutas, que calcula la distancia y los traslados reales; Room guarda
     *   lo que devolvió el servidor.
     * - Sin sesión: ruta personalizada local de visitante (id negativo). Una ruta oficial exige sesión.
     */
    suspend fun guardar(ruta: Ruta, idsRecintos: List<Int>): Result<Int> = runCatching {
        if (idUsuarioActual() == null) {
            if (ruta.tipo == TipoRuta.OFICIAL) {
                throw ErrorApp("Para publicar una ruta oficial inicia sesión con conexión al servidor.")
            }
            return@runCatching rutaDao.rutaAlmacenarLocal(ruta.copy(idUsuario = null), idsRecintos)
        }
        val creada = api.crearRuta(
            RutaEscrituraDto(
                idUsuario = ruta.idUsuario?.toLong(),
                nombre = ruta.nombre,
                descripcion = ruta.descripcion,
                tipo = ruta.tipo.name,
                paradas = idsRecintos.map { ParadaEscrituraDto(it.toLong(), tiempoVisitaMin = 20) }
            )
        )
        val (rutaGuardada, paradas) = creada.aEntidades()
        rutaDao.rutaGuardarDelServidor(rutaGuardada, paradas)
        rutaGuardada.id
    }

    /**
     * Elimina una ruta y sus paradas. Las del servidor (id positivo) se borran primero en ms-rutas.
     */
    suspend fun eliminar(idRuta: Int): Result<Unit> = runCatching {
        if (idRuta > 0) {
            if (idUsuarioActual() == null) {
                throw ErrorApp("Para eliminar esta ruta inicia sesión con conexión al servidor.")
            }
            api.eliminarRuta(idRuta.toLong())
        }
        rutaDao.rutaEliminarConParadas(idRuta)
    }

    companion object {
        private const val INTERVALO_MINIMO_MS = 60_000L

        private val mutex = Mutex()

        @Volatile
        private var ultimoRefresco = 0L

        @Volatile
        private var ultimoUsuario: Int? = null

        /** Arma el repositorio con el DAO de Room, la API de ms-rutas y la sesión actual. */
        fun crear(context: Context): RutaRepository = RutaRepository(
            DatabaseProvider.obtenerBaseDatos(context).rutaDao(),
            ApiClient.obtener(context).rutas.create(RutasApi::class.java),
            TokenStore.obtener(context)::idUsuario
        )
    }
}
