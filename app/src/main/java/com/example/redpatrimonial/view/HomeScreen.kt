package com.example.redpatrimonial.view

import android.Manifest
import android.content.Context
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.example.redpatrimonial.BuildConfig
import com.example.redpatrimonial.model.EstadoApertura
import com.example.redpatrimonial.model.Recinto
import com.example.redpatrimonial.navigation.Routes
import com.example.redpatrimonial.ui.components.AvisoSinConexion
import com.example.redpatrimonial.ui.components.EstadoChip
import com.example.redpatrimonial.ui.components.ImagenPlaceholder
import com.example.redpatrimonial.ui.theme.*
import com.example.redpatrimonial.util.CalculadoraTiempos
import com.example.redpatrimonial.util.MosaicosMapa
import com.example.redpatrimonial.util.Ubicacion
import com.example.redpatrimonial.util.UbicacionProvider
import com.example.redpatrimonial.viewmodel.FavoritoViewModel
import com.example.redpatrimonial.viewmodel.MapaViewModel
import com.example.redpatrimonial.viewmodel.SesionViewModel
import org.osmdroid.config.Configuration
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker

private const val ZOOM_INICIAL = 15.0

/**
 * Pantalla del mapa (CU-01): buscador, mapa real con los recintos, leyenda y tarjeta del recinto tocado.
 *
 * Conceptos de Compose que aparecen aquí:
 * - Una función @Composable describe la interfaz; Compose la vuelve a ejecutar (recompone)
 *   cuando cambia un estado que lee.
 * - viewModel() entrega el ViewModel de esta pantalla; si ya existe (por ejemplo, tras rotar) devuelve el mismo.
 *   Va como parámetro con valor por defecto para poder reemplazarlo en pruebas.
 * - collectAsState() convierte el StateFlow en estado de Compose: cuando Room o el GPS cambian, la pantalla se redibuja.
 * - rememberLauncherForActivityResult pide el permiso de ubicación al abrir el mapa.
 * - weight(1f) hace que el mapa ocupe todo el alto que sobra entre los demás elementos.
 */
@Composable
fun HomeScreen(
    navController: NavController,
    sesionViewModel: SesionViewModel,
    mapaViewModel: MapaViewModel = viewModel(),
    favoritoViewModel: FavoritoViewModel = viewModel()
) {
    val context = LocalContext.current
    val recintos by mapaViewModel.recintos.collectAsState()
    val favoritos by favoritoViewModel.favoritos.collectAsState()
    val ubicacion by UbicacionProvider.ubicacion.collectAsState()
    val seleccionado = recintos.find { it.id == mapaViewModel.idSeleccionado }

    // Pide el permiso de ubicación una vez; si lo concede empieza a leer el GPS.
    // Si lo niega, el mapa funciona igual con la Plaza de Armas como ubicación.
    val pedirPermiso = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { respuesta ->
        if (respuesta.values.any { it }) UbicacionProvider.iniciar(context)
    }
    LaunchedEffect(Unit) {
        if (UbicacionProvider.tienePermiso(context)) {
            UbicacionProvider.iniciar(context)
        } else {
            pedirPermiso.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
        }
    }
    // Al salir del mapa se deja de pedir ubicaciones (ahorra batería); la última queda guardada
    DisposableEffect(Unit) {
        onDispose { UbicacionProvider.detener() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        BarraSuperiorMapa(
            onBuscar = { navController.navigate(Routes.BUSCADOR) },
            onFavoritos = { navController.navigate(Routes.FAVORITOS) },
            onCuenta = {
                val usuario = sesionViewModel.usuario
                navController.navigate(if (usuario != null) Routes.panelSegunRol(usuario.rol) else Routes.LOGIN)
            }
        )

        AvisoSinConexion(
            visible = mapaViewModel.avisoSinConexion,
            onReintentar = { mapaViewModel.refrescar(forzar = true) }
        )

        MapaPatrimonial(
            recintos = recintos,
            idSeleccionado = mapaViewModel.idSeleccionado,
            ubicacion = ubicacion,
            onSeleccionar = { mapaViewModel.seleccionar(it) },
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        )

        LeyendaEstados()

        if (seleccionado != null) {
            val esFavorito = favoritoViewModel.esRecintoFavorito(favoritos, seleccionado.id)
            TarjetaSeleccionado(
                recinto = seleccionado,
                ubicacion = ubicacion,
                esFavorito = esFavorito,
                onFavorito = { favoritoViewModel.alternarRecinto(seleccionado.id, esFavorito) },
                onVerFicha = { navController.navigate(Routes.detalleRecinto(seleccionado.id)) }
            )
        } else {
            Text(
                "Toca un marcador para ver el recinto. Hay ${recintos.size} recintos en la red." +
                    if (ubicacion.esReal) "" else " Sin GPS: las distancias se miden desde la Plaza de Armas.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextoSecundario
            )
        }
    }
}

/**
 * Fila superior del mapa: una caja que parece buscador (al tocarla abre la pantalla Buscador),
 * el botón de favoritos y el botón de cuenta.
 */
@Composable
private fun BarraSuperiorMapa(onBuscar: () -> Unit, onFavoritos: () -> Unit, onCuenta: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Row(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(14.dp))
                .background(FondoTarjeta)
                .clickable(onClick = onBuscar)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Outlined.Search, contentDescription = null, tint = DoradoAntiguo)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Buscar templos…", color = TextoSecundario, fontSize = 14.sp, maxLines = 1)
        }
        IconButton(onClick = onFavoritos) {
            Icon(Icons.Outlined.FavoriteBorder, contentDescription = "Mis favoritos", tint = VerdePatrimonial)
        }
        IconButton(onClick = onCuenta) {
            Icon(Icons.Outlined.AccountCircle, contentDescription = "Mi cuenta", tint = VerdePatrimonial)
        }
    }
}

/**
 * Color del marcador según el estado del recinto.
 */
private fun colorEstado(estado: EstadoApertura): Color {
    return when (estado) {
        EstadoApertura.ABIERTO -> VerdeExito
        EstadoApertura.CERRADO -> RojoError
        EstadoApertura.EN_CELEBRACION -> NaranjaAviso
    }
}

/** Marcador de osmdroid pintado con el color del estado del recinto. mutate() evita teñir los demás. */
private fun iconoRecinto(context: Context, estado: EstadoApertura): Drawable? =
    ContextCompat.getDrawable(context, org.osmdroid.library.R.drawable.marker_default)?.mutate()?.apply {
        setTint(colorEstado(estado).toArgb())
    }

/** Punto azul con borde blanco para la ubicación del usuario ("Tú"). */
private fun iconoUsuario(context: Context): Drawable {
    val tamano = (18 * context.resources.displayMetrics.density).toInt()
    return GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(0xFF2F6FDB.toInt())
        setStroke(tamano / 6, Blanco.toArgb())
        setSize(tamano, tamano)
    }
}

/**
 * Mapa real con osmdroid y mosaicos de MapTiler sobre datos de OpenStreetMap (ver MosaicosMapa).
 * - osmdroid es una vista de Android clásica (MapView), así que se incrusta en Compose con AndroidView:
 *   factory crea la vista una vez y update se ejecuta cada vez que cambian recintos, selección o ubicación.
 * - Los servidores de mosaicos piden identificar la app con un userAgentValue propio (nombre y versión).
 * - El MapView debe seguir el ciclo de vida de la pantalla (onResume/onPause) y liberarse al salir (onDetach).
 * - Cada recinto es un Marker; al tocarlo llama a onSeleccionar. El marcador "Tú" muestra la ubicación GPS.
 * - Sin internet, el mapa muestra los mosaicos que ya tenga guardados; los marcadores salen igual desde Room.
 */
@Composable
private fun MapaPatrimonial(
    recintos: List<Recinto>,
    idSeleccionado: Int?,
    ubicacion: Ubicacion,
    onSeleccionar: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val mapa = remember {
        Configuration.getInstance().apply {
            load(context, context.getSharedPreferences("osmdroid", Context.MODE_PRIVATE))
            // Identifica la app ante el servidor de mosaicos con su nombre y versión
            userAgentValue = "RedPatrimonial-Android/${BuildConfig.VERSION_NAME}"
        }
        MapView(context).apply {
            setTileSource(MosaicosMapa.fuente())
            setMultiTouchControls(true)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.SHOW_AND_FADEOUT)
            controller.setZoom(ZOOM_INICIAL)
            controller.setCenter(GeoPoint(UbicacionProvider.PLAZA_DE_ARMAS.latitud, UbicacionProvider.PLAZA_DE_ARMAS.longitud))
        }
    }
    val iconoTu = remember { iconoUsuario(context) }
    // Solo se centra en el usuario la primera vez que llega una ubicación real; después el usuario mueve el mapa
    var centradoEnUsuario by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observador = LifecycleEventObserver { _, evento ->
            when (evento) {
                Lifecycle.Event.ON_RESUME -> mapa.onResume()
                Lifecycle.Event.ON_PAUSE -> mapa.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observador)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observador)
            mapa.onDetach()
        }
    }

    LaunchedEffect(ubicacion.esReal) {
        if (ubicacion.esReal && !centradoEnUsuario) {
            mapa.controller.animateTo(GeoPoint(ubicacion.latitud, ubicacion.longitud))
            centradoEnUsuario = true
        }
    }

    Box(modifier = modifier.clip(RoundedCornerShape(16.dp))) {
        AndroidView(
            factory = { mapa },
            modifier = Modifier.fillMaxSize(),
            update = { vista ->
                vista.overlays.clear()
                // El seleccionado se agrega al final para que quede encima de los demás
                recintos.sortedBy { it.id == idSeleccionado }.forEach { recinto ->
                    vista.overlays.add(Marker(vista).apply {
                        position = GeoPoint(recinto.latitud, recinto.longitud)
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                        icon = iconoRecinto(context, recinto.estadoActual)
                        alpha = if (idSeleccionado == null || recinto.id == idSeleccionado) 1f else 0.75f
                        title = recinto.nombre
                        setOnMarkerClickListener { _, _ ->
                            onSeleccionar(recinto.id)
                            true
                        }
                    })
                }
                vista.overlays.add(Marker(vista).apply {
                    position = GeoPoint(ubicacion.latitud, ubicacion.longitud)
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                    icon = iconoTu
                    title = if (ubicacion.esReal) "Tú" else "Tú (Plaza de Armas, sin GPS)"
                    // Tocar el punto del usuario no abre ninguna ventana
                    setOnMarkerClickListener { _, _ -> true }
                })
                vista.invalidate()
            }
        )

        // Botón para volver a la ubicación del usuario
        SmallFloatingActionButton(
            onClick = { mapa.controller.animateTo(GeoPoint(ubicacion.latitud, ubicacion.longitud)) },
            containerColor = FondoTarjeta,
            contentColor = VerdePatrimonial,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(10.dp)
        ) {
            Icon(Icons.Outlined.MyLocation, contentDescription = "Ir a mi ubicación")
        }

        // Atribución exigida por las licencias de OpenStreetMap (datos) y del proveedor de mosaicos
        Text(
            MosaicosMapa.atribucion,
            fontSize = 10.sp,
            color = TextoSecundario,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(6.dp)
                .background(Blanco.copy(alpha = 0.8f))
                .padding(horizontal = 4.dp)
        )
    }
}

/**
 * Leyenda de colores de los marcadores. EstadoApertura.entries recorre todos los valores del enum.
 */
@Composable
private fun LeyendaEstados() {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        EstadoApertura.entries.forEach { estado ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(colorEstado(estado))
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(estado.etiqueta, fontSize = 12.sp, color = TextoSecundario)
            }
        }
    }
}

/**
 * Tarjeta del recinto tocado en el mapa: datos, distancia desde el usuario, botón de favorito y botón para ver la ficha.
 */
@Composable
private fun TarjetaSeleccionado(
    recinto: Recinto,
    ubicacion: Ubicacion,
    esFavorito: Boolean,
    onFavorito: () -> Unit,
    onVerFicha: () -> Unit
) {
    val distancia = CalculadoraTiempos.distanciaDesdeUsuarioKm(
        recinto.latitud, recinto.longitud, ubicacion.latitud, ubicacion.longitud
    )

    Card(
        colors = CardDefaults.cardColors(containerColor = FondoTarjeta),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ImagenPlaceholder(texto = recinto.tipo, modifier = Modifier.size(64.dp))
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "${recinto.tipo.uppercase()} · SIGLO ${recinto.siglo}",
                        fontSize = 11.sp,
                        color = Terracota,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(recinto.nombre, fontWeight = FontWeight.SemiBold)
                    Text(
                        "${recinto.direccion} · A ${CalculadoraTiempos.formatearDistancia(distancia)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextoSecundario,
                        maxLines = 2
                    )
                }
                EstadoChip(recinto.estadoActual)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onFavorito,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        if (esFavorito) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = null,
                        tint = Terracota,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (esFavorito) "Guardado" else "Favorito", color = TextoPrincipal)
                }
                Button(
                    onClick = onVerFicha,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = VerdePatrimonial)
                ) {
                    Text("Ver ficha completa")
                }
            }
        }
    }
}
