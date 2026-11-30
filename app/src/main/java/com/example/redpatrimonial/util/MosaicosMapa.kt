package com.example.redpatrimonial.util

import android.util.Log
import com.example.redpatrimonial.BuildConfig
import org.osmdroid.tileprovider.tilesource.ITileSource
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.tileprovider.tilesource.TileSourcePolicy
import org.osmdroid.util.MapTileIndex

/**
 * Fuente de los mosaicos (imágenes de fondo) del mapa.
 * - Con API key (mapa.apikey en local.properties): MapTiler "Streets", hecho con datos de OpenStreetMap.
 * - Sin key: los servidores de OpenStreetMap. Estos pueden responder "Access blocked", porque su política
 *   de uso no los ofrece para apps; sirve solo como respaldo.
 * La key no se sube al repositorio: llega a la app como BuildConfig.MAPA_API_KEY.
 */
object MosaicosMapa {

    private const val TAG = "MosaicosMapa"

    // La URL lleva la key como parámetro, por eso no basta con XYTileSource (que solo arma base + z/x/y.png)
    private class MapTiler(private val key: String) : OnlineTileSourceBase(
        "MapTilerStreets", 0, 20, 256, ".png",
        arrayOf("https://api.maptiler.com/maps/streets-v2/256/"),
        "© MapTiler © OpenStreetMap contributors",
        // Hasta 2 descargas a la vez y respetar la caché que indica el servidor
        TileSourcePolicy(2, TileSourcePolicy.FLAG_NO_PREVENTIVE or TileSourcePolicy.FLAG_USER_AGENT_MEANINGFUL)
    ) {
        override fun getTileURLString(indice: Long): String =
            "${baseUrl}${MapTileIndex.getZoom(indice)}/${MapTileIndex.getX(indice)}/${MapTileIndex.getY(indice)}$mImageFilenameEnding?key=$key"
    }

    /** true si hay key de MapTiler configurada. */
    val conApiKey: Boolean get() = BuildConfig.MAPA_API_KEY.isNotBlank()

    /** Texto de atribución que exige la licencia del proveedor. */
    val atribucion: String get() = if (conApiKey) "© MapTiler © OpenStreetMap" else "© OpenStreetMap"

    fun fuente(): ITileSource {
        if (conApiKey) return MapTiler(BuildConfig.MAPA_API_KEY)
        Log.w(TAG, "Sin mapa.apikey en local.properties: se usan los mosaicos de OpenStreetMap (pueden aparecer bloqueados)")
        return TileSourceFactory.MAPNIK
    }
}
