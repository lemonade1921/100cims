package io.github.lemonade1921.centcims.data

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.text.Normalizer
import java.time.LocalDate
import java.time.MonthDay

@Serializable
data class Summit(
    val id: String,
    val name: String,
    val altitude: Int,
    val comarques: List<String>,
    val lat: Double,
    val lon: Double,
    val essential: Boolean,
) {
    /** Name and comarques without accents or case, so "puigmal" finds "Puigmal" and "valles" finds "Vallès". */
    val searchKey: String by lazy { (name + " " + comarques.joinToString(" ")).foldForSearch() }
}

private val marks = Regex("\\p{Mn}+")
fun String.foldForSearch(): String =
    Normalizer.normalize(this, Normalizer.Form.NFD).replace(marks, "").replace('’', '\'').lowercase()

fun loadSummits(context: Context): List<Summit> =
    context.assets.open("summits.json").bufferedReader().use { Json.decodeFromString<List<Summit>>(it.readText()) }

/** Access limits published by the FEEC. Ascents inside the period are not validated. */
sealed interface Restriction {
    fun appliesOn(date: LocalDate): Boolean

    /** Inclusive period repeated every year; it may run across New Year. */
    data class Seasonal(val from: MonthDay, val to: MonthDay) : Restriction {
        override fun appliesOn(date: LocalDate): Boolean {
            val day = MonthDay.from(date)
            return if (from <= to) day in from..to else day >= from || day <= to
        }
    }

    data object BuildingWorks : Restriction {
        // The FEEC gives no dates, so warn without judging a particular day.
        override fun appliesOn(date: LocalDate) = false
    }
}

/** From feec.cat "Cims amb restriccions d'accés", read on 2026-12-18. */
val restrictions: Map<String, Restriction> = mapOf(
    "la-picossa" to Restriction.Seasonal(MonthDay.of(1, 15), MonthDay.of(6, 15)),
    "les-carcoles" to Restriction.Seasonal(MonthDay.of(1, 15), MonthDay.of(6, 15)),
    "roc-roi" to Restriction.Seasonal(MonthDay.of(12, 1), MonthDay.of(6, 1)),
    "sant-salvador-de-les-espases" to Restriction.BuildingWorks,
)
