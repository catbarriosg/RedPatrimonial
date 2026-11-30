package com.example.redpatrimonial.repository

import android.content.Context
import com.example.redpatrimonial.dao.RecintoDao
import com.example.redpatrimonial.database.DatabaseProvider
import com.example.redpatrimonial.model.AperturaEspecial
import com.example.redpatrimonial.model.EstadoApertura
import com.example.redpatrimonial.model.HistorialEstado
import com.example.redpatrimonial.model.Recinto
import com.example.redpatrimonial.network.ApiClient
import com.example.redpatrimonial.network.api.RecintosApi
import com.example.redpatrimonial.network.dto.aEntidad
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Repositorio de recintos: la capa entre los ViewModels y los orígenes de datos.
 * - Room es la caché: las pantallas siempre leen los Flow del DAO, así funcionan sin conexión.
 * - refrescar() descarga los recintos de ms-recintos y reemplaza la caché; Room avisa a las pantallas solo.
 * Recibe el DAO y la API por el constructor; crear(context) arma ambos.
 */
class RecintoRepository(
    private val recintoDao: RecintoDao,
    private val api: RecintosApi
) {
    /**
     * Recintos activos (Flow que se actualiza solo).
     */
    fun listar(): Flow<List<Recinto>> {
        return recintoDao.recintoListar()
    }

    /**
     * Descarga recintos y horarios desde ms-recintos y reemplaza la caché de Room.
     * - Si falla la red, devuelve Result.failure y la caché queda intacta (la pantalla sigue mostrando datos).
     * - Si se refrescó hace menos de un minuto, no vuelve a descargar (varias pantallas lo piden al abrirse),
     *   salvo que forzar sea true.
     * - Los horarios se piden en paralelo (async); si falla el de un recinto se conservan los de la caché.
     */
    suspend fun refrescar(forzar: Boolean = false): Result<Unit> = mutex.withLock {
        if (!forzar && System.currentTimeMillis() - ultimoRefresco < INTERVALO_MINIMO_MS) {
            return Result.success(Unit)
        }
        runCatching {
            val remotos = api.listarRecintos()
            val locales = recintoDao.recintoListarTodosUnaVez().associateBy { it.id }
            val recintos = coroutineScope {
                remotos.filter { it.id != null }.map { dto ->
                    async {
                        val horarios = runCatching { api.listarHorarios(dto.id!!) }.getOrNull()
                        dto.aEntidad(horarios, locales[dto.id!!.toInt()])
                    }
                }.awaitAll()
            }
            recintoDao.recintoReemplazarTodos(recintos)
            ultimoRefresco = System.currentTimeMillis()
        }
    }

    /**
     * Un recinto por id.
     */
    fun obtener(id: Int): Flow<Recinto?> {
        return recintoDao.recintoObtener(id)
    }

    /**
     * Recinto a cargo de un encargado.
     */
    fun obtenerPorEncargado(idEncargado: Int): Flow<Recinto?> {
        return recintoDao.recintoObtenerPorEncargado(idEncargado)
    }

    /**
     * Registra un recinto nuevo (CU-24).
     */
    suspend fun registrar(recinto: Recinto) {
        recintoDao.recintoAlmacenar(recinto)
    }

    /**
     * Guarda los cambios de la ficha (CU-16).
     */
    suspend fun actualizar(recinto: Recinto) {
        recintoDao.recintoActualizar(recinto)
    }

    /**
     * CU-17: cambia el estado del recinto y deja registro en el historial.
     * Agrupa dos operaciones del DAO en una sola acción del negocio; por eso esta lógica vive en el repositorio.
     */
    suspend fun cambiarEstado(recinto: Recinto, nuevoEstado: EstadoApertura) {
        recintoDao.recintoCambiarEstado(recinto.id, nuevoEstado)
        recintoDao.historialAlmacenar(
            HistorialEstado(
                idRecinto = recinto.id,
                estadoAnterior = recinto.estadoActual,
                estadoNuevo = nuevoEstado
            )
        )
    }

    /**
     * Historial de cambios de estado de un recinto.
     */
    fun listarHistorial(idRecinto: Int): Flow<List<HistorialEstado>> {
        return recintoDao.historialListar(idRecinto)
    }

    /**
     * Guarda una apertura especial (CU-18).
     */
    suspend fun programarApertura(apertura: AperturaEspecial) {
        recintoDao.aperturaAlmacenar(apertura)
    }

    /**
     * Aperturas especiales de un recinto.
     */
    fun listarAperturas(idRecinto: Int): Flow<List<AperturaEspecial>> {
        return recintoDao.aperturaListar(idRecinto)
    }

    companion object {
        private const val INTERVALO_MINIMO_MS = 60_000L

        // Compartidos por todas las instancias: hay un repositorio por ViewModel, pero una sola caché
        private val mutex = Mutex()

        @Volatile
        private var ultimoRefresco = 0L

        /** Arma el repositorio con el DAO de Room y la API de ms-recintos. */
        fun crear(context: Context): RecintoRepository = RecintoRepository(
            DatabaseProvider.obtenerBaseDatos(context).recintoDao(),
            ApiClient.obtener(context).recintos.create(RecintosApi::class.java)
        )
    }
}
