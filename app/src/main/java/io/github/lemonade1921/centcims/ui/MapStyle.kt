package io.github.lemonade1921.centcims.ui

import android.content.Context

private val lightMap = mapOf(
    "bg" to "#eef0e4", "water" to "#a8cfe0", "waterText" to "#34687f", "forest" to "#cfe0be", "scrub" to "#dde5c8",
    "rock" to "#dfdcd2", "park" to "#c3dcb4", "urban" to "#e2ddd4", "sand" to "#f1e7c6", "ice" to "#f4fafc",
    "road" to "#ffffff", "roadCase" to "#c3bcae",
    "major" to "#fbe3a6", "majorCase" to "#cfae62", "highway" to "#f2b880", "highwayCase" to "#c98345",
    "path" to "#9a5a38", "track" to "#a38663", "rail" to "#8f9490", "border" to "#8a7396",
    "text" to "#333a34", "textSoft" to "#5b665d", "halo" to "#f7f8f0", "peak" to "#6b4a35",
    "reliefFar" to "0.75", "reliefNear" to "0.85", "reliefClose" to "0.5", "reliefWhite" to "1",
)
private val darkMap = mapOf(
    "bg" to "#252c25", "water" to "#24566c", "waterText" to "#86b7cb", "forest" to "#283d2b", "scrub" to "#2f3a2b",
    "rock" to "#3b3e3a", "park" to "#2b4530", "urban" to "#393a37", "sand" to "#35311f", "ice" to "#37424a",
    "road" to "#474d47", "roadCase" to "#151a15",
    "major" to "#6b5f3d", "majorCase" to "#151a15", "highway" to "#855a35", "highwayCase" to "#151a15",
    "path" to "#c98a62", "track" to "#8c7355", "rail" to "#697069", "border" to "#8f7ba0",
    "text" to "#dde2d8", "textSoft" to "#a3aca2", "halo" to "#10150f", "peak" to "#d3b09a",
    "reliefFar" to "0.8", "reliefNear" to "0.9", "reliefClose" to "0.55", "reliefWhite" to "0.5",
)

/** Fills the colours and relief strength of assets/map_style.json. Every source in it is an asset:// file inside the APK. */
fun mapStyle(context: Context, dark: Boolean): String {
    val colors = if (dark) darkMap else lightMap
    val template = context.assets.open("map_style.json").bufferedReader().use { it.readText() }
    return Regex("\\$(\\w+)").replace(template) { colors.getValue(it.groupValues[1]) }
}
