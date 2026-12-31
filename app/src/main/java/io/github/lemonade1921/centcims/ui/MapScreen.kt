package io.github.lemonade1921.centcims.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.os.Bundle
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.createBitmap
import androidx.core.view.doOnLayout
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.lemonade1921.centcims.CimsViewModel
import io.github.lemonade1921.centcims.R
import io.github.lemonade1921.centcims.StatusFilter
import io.github.lemonade1921.centcims.UiState
import io.github.lemonade1921.centcims.data.Summit
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression.get
import org.maplibre.android.style.expressions.Expression.interpolate
import org.maplibre.android.style.expressions.Expression.linear
import org.maplibre.android.style.expressions.Expression.literal
import org.maplibre.android.style.expressions.Expression.stop
import org.maplibre.android.style.expressions.Expression.zoom
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory.*
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonOptions
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point

private const val SUMMITS = "summits"
private const val SUMMIT_LABELS = "summit-labels"
private val HOME: LatLngBounds = LatLngBounds.from(42.9, 3.35, 40.5, 0.15)
private val LIMITS: LatLngBounds = LatLngBounds.from(43.1, 3.6, 40.3, -0.1)

@Composable
fun MapScreen(model: CimsViewModel, ui: UiState, focus: String?, onFocused: () -> Unit, bottom: Dp) {
    val context = LocalContext.current
    val dark = LocalDarkTheme.current
    val settings by model.settings.collectAsStateWithLifecycle()
    val colors = MaterialTheme.colorScheme
    val density = LocalDensity.current
    var camera by rememberSaveable { mutableStateOf<CameraPosition?>(null) }
    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    var style by remember { mutableStateOf<Style?>(null) }
    var about by rememberSaveable { mutableStateOf(false) }
    val barHeight by rememberUpdatedState(with(density) { bottom.roundToPx() })
    val onSelect by rememberUpdatedState { id: String -> model.selectedId = id }

    val mapDescription = stringResource(R.string.map_description)
    val view = remember {
        // A SurfaceView, not textureMode(true): a TextureView copies the whole map once more on every frame.
        val options = MapLibreMapOptions.createFromAttributes(context)
            .textureMode(false)
            .foregroundLoadColor(colors.surface.toArgb())
        MapView(context, options).apply {
            onCreate(Bundle())
            contentDescription = mapDescription
        }
    }
    MapLifecycle(view)

    LaunchedEffect(view) {
        view.getMapAsync { m ->
            m.uiSettings.apply {
                // Attribution is always visible as text in the corner instead.
                isLogoEnabled = false
                isAttributionEnabled = false
                isTiltGesturesEnabled = false
                setCompassMargins(0, with(density) { 112.dp.roundToPx() }, with(density) { 16.dp.roundToPx() }, 0)
            }
            m.setLatLngBoundsForCameraTarget(LIMITS)
            m.setMinZoomPreference(6.0)
            m.setMaxZoomPreference(17.0)
            val saved = camera
            if (saved != null) m.cameraPosition = saved
            // Fitting the bounds needs the size of the view.
            else view.doOnLayout { m.moveCamera(CameraUpdateFactory.newLatLngBounds(HOME, 0, 0, 0, barHeight)) }
            // Saved as it changes: on leaving the tab, the saved state is written before the map is disposed.
            m.addOnCameraIdleListener { camera = m.cameraPosition }
            m.addOnMapClickListener { point ->
                val p = m.projection.toScreenLocation(point)
                val r = with(density) { 18.dp.toPx() }
                val hits = m.queryRenderedFeatures(android.graphics.RectF(p.x - r, p.y - r, p.x + r, p.y + r), SUMMITS)
                val nearest = hits.minByOrNull {
                    val g = it.geometry() as Point
                    point.distanceTo(LatLng(g.latitude(), g.longitude()))
                }
                nearest?.let { onSelect(it.getStringProperty("id")) } != null
            }
            map = m
        }
    }

    LaunchedEffect(map, dark, colors) {
        style = null
        val icons = mapOf(
            "done" to peakIcon(context, colors.primary, colors.surface, done = true),
            "essential" to peakIcon(context, if (dark) Color(0xFFFF9A5C) else Color(0xFFE0661C), colors.surface),
            "other" to peakIcon(context, if (dark) Color(0xFFB5BDB4) else Color(0xFF5E6A62), colors.surface),
        )
        map?.setStyle(Style.Builder().fromJson(mapStyle(context, dark))) { s ->
            icons.forEach { (name, bitmap) -> s.addImage(name, bitmap) }
            // Above this zoom the same tiles are reused instead of being cut again at every step.
            s.addSource(GeoJsonSource(SUMMITS, GeoJsonOptions().withMaxZoom(12)))
            s.addLayer(
                SymbolLayer(SUMMITS, SUMMITS).withProperties(
                    iconImage(get("icon")),
                    iconSize(interpolate(linear(), zoom(), stop(6, 0.45f), stop(9, 0.7f), stop(12, 1f))),
                    iconAllowOverlap(true),
                    iconIgnorePlacement(true),
                    symbolSortKey(get("rank")),
                ),
            )
            s.addLayer(
                SymbolLayer(SUMMIT_LABELS, SUMMITS).withProperties(
                    textField(get("label")),
                    textFont(arrayOf("NotoSans-Medium")),
                    textSize(interpolate(linear(), zoom(), stop(9, 11f), stop(13, 14f))),
                    textAnchor(Property.TEXT_ANCHOR_TOP),
                    textOffset(arrayOf(0f, 0.9f)),
                    textMaxWidth(8f),
                    textColor(colors.onSurface.toArgb()),
                    textHaloColor(colors.surface.toArgb()),
                    textHaloWidth(1.6f),
                    // Lower keys are placed first: keep essential names when there is no room for all.
                    symbolSortKey(get("labelRank")),
                ).apply { minZoom = 9f },
            )
            style = s
        }
    }

    val shown = remember(ui, model.status, model.essentialOnly) {
        ui.summits.filter { model.matches(it, ui.progress.done) }
    }
    LaunchedEffect(style, shown) {
        style?.getSourceAs<GeoJsonSource>(SUMMITS)
            ?.setGeoJson(FeatureCollection.fromFeatures(shown.map { it.toFeature(it.id in ui.progress.done) }))
    }
    LaunchedEffect(style, settings.relief) {
        style?.getLayer("relief")?.setProperties(visibility(if (settings.relief) Property.VISIBLE else Property.NONE))
    }
    LaunchedEffect(map, focus) {
        val m = map ?: return@LaunchedEffect
        val summit = focus?.let(ui.byId::get) ?: return@LaunchedEffect
        // A filter must not hide the summit the user asked to see.
        if (!model.matches(summit, ui.progress.done)) {
            model.status = StatusFilter.All
            model.essentialOnly = false
        }
        m.animateCamera(CameraUpdateFactory.newLatLngZoom(LatLng(summit.lat, summit.lon), 13.0), 900)
        onFocused()
    }

    Box(Modifier.fillMaxSize()) {
        AndroidView({ view }, Modifier.fillMaxSize())
        SummitFilters(
            model,
            Modifier.align(Alignment.TopCenter).windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 12.dp, vertical = 8.dp),
        )
        FloatingActionButton(
            onClick = {
                map?.let { m ->
                    m.getCameraForLatLngBounds(HOME, intArrayOf(0, 0, 0, barHeight), 0.0, 0.0)
                        ?.let { m.animateCamera(CameraUpdateFactory.newCameraPosition(it)) }
                }
            },
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = bottom + 4.dp).bouncy(0.86f),
        ) { Icon(painterResource(R.drawable.ic_recenter), stringResource(R.string.map_show_all)) }
        Surface(
            onClick = { about = true },
            modifier = Modifier.align(Alignment.BottomStart).padding(start = 8.dp, bottom = bottom + 4.dp).bouncy(),
            shape = MaterialTheme.shapes.small,
            color = colors.surface.copy(alpha = 0.85f),
        ) {
            Text(
                stringResource(R.string.map_attribution),
                Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
    if (about) AboutDialog { about = false }
}

private fun Summit.toFeature(done: Boolean): Feature =
    Feature.fromGeometry(Point.fromLngLat(lon, lat)).apply {
        addStringProperty("id", id)
        addStringProperty("label", "$name\n$altitude m")
        addStringProperty("icon", if (done) "done" else if (essential) "essential" else "other")
        addNumberProperty("rank", if (done) 2 else if (essential) 1 else 0)
        addNumberProperty("labelRank", (if (essential) 0 else 10_000) - altitude)
    }

@Composable
private fun MapLifecycle(view: MapView) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, view) {
        var started = false
        var resumed = false
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> { view.onStart(); started = true }
                Lifecycle.Event.ON_RESUME -> { view.onResume(); resumed = true }
                Lifecycle.Event.ON_PAUSE -> { view.onPause(); resumed = false }
                Lifecycle.Event.ON_STOP -> { view.onStop(); started = false }
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            if (resumed) view.onPause()
            if (started) view.onStop()
            view.onDestroy()
        }
    }
}

/** A mountain marker. Climbed summits also get a tick, so the state never depends on colour alone. */
private fun peakIcon(context: Context, fill: Color, edge: Color, done: Boolean = false): Bitmap {
    val d = context.resources.displayMetrics.density
    val size = (30 * d).toInt()
    val bitmap = createBitmap(size, size)
    val canvas = Canvas(bitmap)
    canvas.scale(d, d)
    val shape = Path().apply {
        moveTo(15f, 4f); lineTo(27f, 25f); lineTo(3f, 25f); close()
    }
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
        style = Paint.Style.STROKE
        strokeWidth = 6f
        color = edge.toArgb()
    }
    canvas.drawPath(shape, paint)
    paint.style = Paint.Style.FILL_AND_STROKE
    paint.strokeWidth = 2.5f
    paint.color = fill.toArgb()
    canvas.drawPath(shape, paint)
    if (done) {
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2.6f
        paint.color = edge.toArgb()
        canvas.drawPath(Path().apply { moveTo(10.5f, 18.5f); lineTo(14f, 22f); lineTo(20f, 15.5f) }, paint)
    }
    return bitmap
}
