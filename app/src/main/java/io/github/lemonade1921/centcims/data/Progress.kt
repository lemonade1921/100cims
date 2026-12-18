package io.github.lemonade1921.centcims.data

import java.time.LocalDate

/** The challenge began on this day; earlier ascents are not valid. */
val CHALLENGE_START: LocalDate = LocalDate.of(2006, 7, 1)

/** From this day the first hundred must be essential summits. */
val ESSENTIAL_RULE_START: LocalDate = LocalDate.of(2019, 7, 1)

const val STAGE_SIZE = 100
const val MAX_STAGE = 5

data class ComarcaProgress(val name: String, val done: Int, val total: Int)

data class Progress(
    /** Distinct summits with at least one valid ascent. */
    val done: Set<String>,
    val essentialDone: Int,
    val essentialTotal: Int,
    /** Summits that count towards the first 100: essentials, plus any summit climbed before July 2019. */
    val firstHundred: Int,
    val total: Int,
    /** Completed stages, 0..5 (2 means "2x100 Cims"). */
    val stagesDone: Int,
    val comarques: List<ComarcaProgress>,
    /** Ascents per calendar year, newest first. */
    val byYear: List<Pair<Int, Int>>,
    val highest: Summit?,
) {
    /** Number inside the current stage, out of [STAGE_SIZE]. */
    val stageCount: Int
        get() = when {
            stagesDone == 0 -> firstHundred
            stagesDone >= MAX_STAGE -> STAGE_SIZE
            else -> done.size - stagesDone * STAGE_SIZE
        }

    /** Climbed, but on hold until the first hundred is complete. */
    val onHold: Int get() = if (stagesDone == 0) done.size - firstHundred else 0
}

fun computeProgress(summits: List<Summit>, ascents: List<Ascent>): Progress {
    val byId = summits.associateBy { it.id }
    val valid = ascents.filter { it.summitId in byId && it.date >= CHALLENGE_START }
    val done = valid.mapTo(mutableSetOf()) { it.summitId }
    val beforeRule = valid.filter { it.date < ESSENTIAL_RULE_START }.mapTo(mutableSetOf()) { it.summitId }
    val firstHundred = done.count { byId.getValue(it).essential || it in beforeRule }
    val stages = if (firstHundred < STAGE_SIZE) 0 else (done.size / STAGE_SIZE).coerceAtMost(MAX_STAGE)
    return Progress(
        done = done,
        essentialDone = done.count { byId.getValue(it).essential },
        essentialTotal = summits.count { it.essential },
        firstHundred = firstHundred,
        total = summits.size,
        stagesDone = stages,
        comarques = summits.flatMap { s -> s.comarques.map { it to s } }
            .groupBy({ it.first }, { it.second })
            .map { (name, list) -> ComarcaProgress(name, list.count { it.id in done }, list.size) }
            .sortedWith(compareByDescending<ComarcaProgress> { it.done.toFloat() / it.total }.thenBy { it.name }),
        byYear = valid.groupingBy { it.date.year }.eachCount().toList().sortedByDescending { it.first },
        highest = done.mapNotNull(byId::get).maxByOrNull { it.altitude },
    )
}
