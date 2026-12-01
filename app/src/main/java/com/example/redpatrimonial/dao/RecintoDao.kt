package com.example.redpatrimonial.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.redpatrimonial.model.AperturaEspecial
import com.example.redpatrimonial.model.EstadoApertura
import com.example.redpatrimonial.model.HistorialEstado
import com.example.redpatrimonial.model.Recinto
import kotlinx.coroutines.flow.Flow

/**
 * DAO (Data Access Object) de recintos, historial de estados y aperturas especiales.
 *
 * Es una interfaz: no escribimos el código, Room lo genera al compilar a partir de las anotaciones.
 * - @Insert / @Update: Room arma el INSERT o UPDATE a partir de la entidad.
 * - @Query: escribimos el SQL; los :parametros se reemplazan por los argumentos de la función.
 * - Las funciones "suspend" escriben en la base y deben llamarse desde una corrutina,
 *   así no bloquean la pantalla mientras trabajan.
 * - Las funciones que devuelven Flow no son suspend: entregan los datos y vuelven a emitir
 *   automáticamente cada vez que la tabla cambia. Así la pantalla se actualiza sola.
 */
@Dao
interface RecintoDao {

    /**
     * Inserta un recinto y devuelve el id que le asignó SQLite (tipo Long).
     */
    @Insert
    suspend fun recintoAlmacenar(recinto: Recinto): Long

    /**
     * Inserta una lista completa de recintos. Se usa para cargar los datos de prueba.
     */
    @Insert
    suspend fun recintoAlmacenarTodos(recintos: List<Recinto>)

    /**
     * Actualiza todas las columnas del recinto que tenga el mismo id (CU-16, editar ficha).
     */
    @Update
    suspend fun recintoActualizar(recinto: Recinto)

    /**
     * Recintos activos ordenados por nombre. Devuelve un Flow: se vuelve a emitir con cada cambio.
     */
    @Query("SELECT * FROM recintos WHERE activo = 1 ORDER BY nombre")
    fun recintoListar(): Flow<List<Recinto>>

    /**
     * Un recinto por su id. Es Recinto? (nullable) porque puede no existir.
     */
    @Query("SELECT * FROM recintos WHERE id = :id")
    fun recintoObtener(id: Int): Flow<Recinto?>

    /**
     * Recinto a cargo de un usuario encargado. Lo usan los paneles del encargado.
     */
    @Query("SELECT * FROM recintos WHERE idEncargado = :idEncargado LIMIT 1")
    fun recintoObtenerPorEncargado(idEncargado: Int): Flow<Recinto?>

    /**
     * Cambia solo la columna estadoActual, sin tocar el resto de la ficha (CU-17).
     */
    @Query("UPDATE recintos SET estadoActual = :estado WHERE id = :id")
    suspend fun recintoCambiarEstado(id: Int, estado: EstadoApertura)

    /**
     * Guarda un registro en el historial de cambios de estado.
     */
    @Insert
    suspend fun historialAlmacenar(historial: HistorialEstado)

    /**
     * Historial de un recinto, del cambio más reciente al más antiguo (DESC).
     */
    @Query("SELECT * FROM historial_estado WHERE idRecinto = :idRecinto ORDER BY fechaHora DESC")
    fun historialListar(idRecinto: Int): Flow<List<HistorialEstado>>

    /**
     * Guarda una apertura especial (CU-18).
     */
    @Insert
    suspend fun aperturaAlmacenar(apertura: AperturaEspecial)

    /**
     * Aperturas especiales de un recinto ordenadas por fecha.
     */
    @Query("SELECT * FROM aperturas_especiales WHERE idRecinto = :idRecinto ORDER BY fecha")
    fun aperturaListar(idRecinto: Int): Flow<List<AperturaEspecial>>

    // ---- Caché del servidor (CU-04): las aperturas usan el id de ms-recintos ----

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun aperturaGuardarTodas(aperturas: List<AperturaEspecial>)

    @Query("DELETE FROM aperturas_especiales WHERE idRecinto = :idRecinto")
    suspend fun aperturaBorrarDeRecinto(idRecinto: Int)

    /** Ids de las aperturas ya guardadas de un recinto: al sincronizar, las demás son nuevas (CU-07). */
    @Query("SELECT id FROM aperturas_especiales WHERE idRecinto = :idRecinto")
    suspend fun aperturaIds(idRecinto: Int): List<Int>

    /**
     * Reemplaza las aperturas de un recinto por las que entregó el servidor, en una transacción.
     * Así un visitante ve las aperturas que programó el encargado desde otro teléfono.
     */
    @Transaction
    suspend fun aperturaSincronizarRecinto(idRecinto: Int, aperturas: List<AperturaEspecial>) {
        aperturaBorrarDeRecinto(idRecinto)
        aperturaGuardarTodas(aperturas)
    }

    /**
     * Lista completa de recintos (incluye inactivos), para conservar horarios al refrescar desde la API.
     */
    @Query("SELECT * FROM recintos")
    suspend fun recintoListarTodosUnaVez(): List<Recinto>

    @Query("DELETE FROM recintos")
    suspend fun recintoBorrarTodos()

    /**
     * Reemplaza la caché de recintos por la lista que llegó del backend.
     * @Transaction: borrar e insertar ocurren juntos; la pantalla nunca ve la tabla vacía.
     */
    @Transaction
    suspend fun recintoReemplazarTodos(recintos: List<Recinto>) {
        recintoBorrarTodos()
        recintoAlmacenarTodos(recintos)
    }
}
