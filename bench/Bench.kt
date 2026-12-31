package io.github.lemonade1921.centcims.ui

import android.os.Handler
import android.os.Looper
import android.util.Log
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView

fun bench(view: MapView, m: MapLibreMap) {
    val h = Handler(Looper.getMainLooper())
    val gaps = mutableListOf<Double>()
    var enc = 0.0; var ren = 0.0; var last = 0L; var draws = 0L; var on = false
    view.addOnDidFinishRenderingFrameListener(MapView.OnDidFinishRenderingFrameWithStatsListener { _, s ->
        if (on) {
            val now = System.nanoTime()
            if (last != 0L) gaps += (now - last) / 1e6
            last = now; enc += s.encodingTime; ren += s.renderingTime; draws += s.numDrawCalls
        }
    })
    val places = listOf(LatLng(42.43, 2.0), LatLng(41.77, 2.43), LatLng(42.6, 1.5), LatLng(41.35, 1.2))
    fun pass(name: String, done: () -> Unit) {
        gaps.clear(); enc = 0.0; ren = 0.0; last = 0; draws = 0; on = true
        val steps = places.flatMap { listOf(it to 13.0, it to 8.0) }
        fun step(i: Int) {
            if (i == steps.size) {
                on = false
                val s = gaps.sorted(); val n = s.size.coerceAtLeast(1)
                Log.i("BENCH", "$name frames=${s.size} fps=%.1f mean=%.0fms p95=%.0fms max=%.0fms encode=%.1f render=%.1f draws=%d"
                    .format(java.util.Locale.ROOT, 1000 * n / s.sum(), s.sum() / n, s[(n * .95).toInt().coerceAtMost(n - 1)], s.last(), enc / n * 1000, ren / n * 1000, draws / n))
                h.postDelayed(done, 3000); return
            }
            m.animateCamera(CameraUpdateFactory.newLatLngZoom(steps[i].first, steps[i].second), 2500, object : MapLibreMap.CancelableCallback {
                override fun onCancel() { h.post { step(i + 1) } }
                override fun onFinish() { h.post { step(i + 1) } }
            })
        }
        step(0)
    }
    h.postDelayed({ pass("cold") { pass("warm1") { pass("warm2") { Log.i("BENCH", "DONE") } } } }, 40000)
}
