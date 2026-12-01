package com.example.redpatrimonial.repository

import android.content.Context
import com.example.redpatrimonial.dao.RecintoDao
import com.example.redpatrimonial.database.DatabaseProvider
import com.example.redpatrimonial.model.AperturaEspecial
import com.example.redpatrimonial.model.EstadoApertura
import com.example.redpatrimonial.model.HistorialEstado
import com.example.redpatrimonial.model.Recinto
import com.example.redpatrimonial.network.ApiClient
import com.example.redpatrimonial.network.ErrorApp
import com.example.redpatrimonial.network.TokenStore
import com.example.redpatrimonial.network.api.RecintosApi
import com.example.redpatrimonial.network.dto.AperturaApiDto
import com.example.redpatrimonial.network.dto.CambioEstadoApiDto
import com.example.redpatrimonial.network.dto.MultimediaApiDto
import com.example.redpatrimonial.network.dto.NuevaComunaDto
import com.example.redpatrimonial.network.dto.RecintoEscrituraDto
import com.example.redpatrimonial.network.dto.aEntidad
import com.example.redpatrimonial.network.dto.horariosHaciaApi
import com.example.redpatrimonial.util.AvisosNovedades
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
    private val api: RecintosApi,
    // Id del usuario con sesión (con token) o null; se pasa como función para leer siempre el valor actual
    private val idUsuarioActual: () -> Int?,
    // CU-07: recintos en favoritos y aviso de aperturas especiales nuevas (AvisosNovedades)
    private val idsFavoritos: suspend () -> List<Int> = { emptyList() },
    private val avisarAperturas: suspend (Int, List<AperturaEspecial>) -> Unit = { _, _ -> }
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

    // ---- Escrituras ----
    // Primero se guardan en ms-recintos (con token) y, si el servidor acepta, se copian a Room.
    // Si falla (sin red, sin sesión, sin permiso o datos inválidos) devuelven Result.failure y
    // Room queda igual; el ViewModel muestra el mensaje con mensajeParaUsuario().

    /** Id del usuario con sesión; sin token no se puede escribir en el servidor. */
    private fun idConSesion(): Long =
        idUsuarioActual()?.toLong() ?: throw ErrorApp("Para guardar cambios inicia sesión con conexión al servidor.")

    /**
     * El backend identifica comuna y tipo por id; la app los guarda por nombre.
     * Si la comuna no existe y crearComuna es true (registro de nodo por el admin), se crea.
     */
    private suspend fun idsCatalogo(comuna: String, tipo: String, crearComuna: Boolean): Pair<Long, Long> {
        val idComuna = api.listarComunas().firstOrNull { it.nombre.equals(comuna.trim(), ignoreCase = true) }?.id
            ?: if (crearComuna) api.crearComuna(NuevaComunaDto(comuna.trim())).id else null
        val idTipo = api.listarTiposRecinto().firstOrNull { it.nombre.equals(tipo.trim(), ignoreCase = true) }?.id
        return Pair(
            idComuna ?: throw ErrorApp("La comuna \"$comuna\" no existe en el servidor."),
            idTipo ?: throw ErrorApp("El tipo \"$tipo\" no existe en el servidor.")
        )
    }

    private fun Recinto.aEscritura(idComuna: Long, idTipo: Long, idAdmin: Long?) = RecintoEscrituraDto(
        nombreOficial = nombre,
        idComuna = idComuna,
        idTipo = idTipo,
        idEncargado = idEncargado?.toLong(),
        idAdminRegistro = idAdmin,
        direccion = direccion,
        latitud = latitud,
        longitud = longitud,
        resenaHistorica = resenaHistorica,
        categoria = categoria,
        estilo = estilo,
        siglo = siglo
    )

    /**
     * Registra un recinto nuevo (CU-24, solo ADMIN). Room guarda el recinto con el id que asignó el servidor.
     */
    suspend fun registrar(recinto: Recinto): Result<Unit> = runCatching {
        val idAdmin = idConSesion()
        val (idComuna, idTipo) = idsCatalogo(recinto.comuna, recinto.tipo, crearComuna = true)
        val creado = api.registrarRecinto(recinto.aEscritura(idComuna, idTipo, idAdmin))
        // Aún no tiene horarios en el servidor: se conservan los textos del formulario ("Por definir")
        recintoDao.recintoAlmacenar(creado.aEntidad(horarios = null, anterior = recinto))
    }

    /**
     * Guarda los cambios de la ficha (CU-16): datos del recinto y horario semanal.
     * Los horarios deben venir validados con esHorarioValido ("HH:MM - HH:MM" o "Cerrado").
     */
    suspend fun actualizar(recinto: Recinto): Result<Unit> = runCatching {
        idConSesion()
        val (idComuna, idTipo) = idsCatalogo(recinto.comuna, recinto.tipo, crearComuna = false)
        val id = recinto.id.toLong()
        val actualizado = api.actualizarRecinto(id, recinto.aEscritura(idComuna, idTipo, idAdmin = null))
        val horarios = api.reemplazarHorarios(
            id, horariosHaciaApi(recinto.horarioSemana, recinto.horarioSabado, recinto.horarioDomingo)
        )
        recintoDao.recintoActualizar(actualizado.aEntidad(horarios, anterior = recinto))
    }

    /**
     * CU-17: cambia el estado del recinto y deja registro en el historial.
     * El servidor guarda su propio historial; en Room se agrega la entrada para verla sin conexión.
     */
    suspend fun cambiarEstado(recinto: Recinto, nuevoEstado: EstadoApertura): Result<Unit> = runCatching {
        val idUsuario = idConSesion()
        api.cambiarEstado(recinto.id.toLong(), CambioEstadoApiDto(nuevoEstado.name, idUsuario))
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
    suspend fun programarApertura(apertura: AperturaEspecial): Result<Unit> = runCatching {
        val idUsuario = idConSesion()
        val creada = api.programarApertura(
            apertura.idRecinto.toLong(),
            AperturaApiDto(apertura.fecha, apertura.horaInicio, apertura.horaFin, apertura.motivo, idUsuario)
        )
        // Se guarda con el id del servidor, para que la próxima sincronización no la duplique
        recintoDao.aperturaGuardarTodas(listOf(creada.aEntidad(apertura.idRecinto)))
    }

    /**
     * CU-04: descarga las aperturas especiales de un recinto (endpoint público) y reemplaza las guardadas.
     * Así el visitante ve las que programó el encargado desde su propio teléfono.
     */
    suspend fun refrescarAperturas(idRecinto: Int): Result<Unit> = runCatching {
        val aperturas = api.listarAperturas(idRecinto.toLong())
            .filter { it.id != null }
            .map { it.aEntidad(idRecinto) }
        // CU-07: las aperturas que no estaban guardadas son novedades
        val conocidas = recintoDao.aperturaIds(idRecinto).toSet()
        recintoDao.aperturaSincronizarRecinto(idRecinto, aperturas)
        val nuevas = aperturas.filter { it.id !in conocidas }
        if (nuevas.isNotEmpty()) {
            runCatching { avisarAperturas(idRecinto, nuevas) }
        }
    }

    /**
     * CU-07: revisa las aperturas especiales de los recintos en favoritos, para avisar si abren
     * de forma especial. Se llama junto con la sincronización general (mapa y eventos).
     */
    suspend fun refrescarAperturasDeFavoritos() {
        idsFavoritos().forEach { refrescarAperturas(it) }
    }

    /**
     * CU-03: galería multimedia del recinto, leída directo del servidor (no se guarda en Room).
     * Sin conexión devuelve Result.failure y la ficha muestra imágenes de referencia.
     */
    suspend fun listarMultimedia(idRecinto: Int): Result<List<MultimediaApiDto>> = runCatching {
        api.listarMultimedia(idRecinto.toLong()).filter { !it.url.isNullOrBlank() }.sortedBy { it.orden ?: Int.MAX_VALUE }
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

        /** Arma el repositorio con el DAO de Room, la API de ms-recintos, la sesión actual y los avisos (CU-07). */
        fun crear(context: Context): RecintoRepository {
            val baseDatos = DatabaseProvider.obtenerBaseDatos(context)
            return RecintoRepository(
                baseDatos.recintoDao(),
                ApiClient.obtener(context).recintos.create(RecintosApi::class.java),
                TokenStore.obtener(context)::idUsuario,
                baseDatos.favoritoDao()::favoritoIdsRecintos,
                AvisosNovedades(context)::aperturasNuevas
            )
        }
    }
}
