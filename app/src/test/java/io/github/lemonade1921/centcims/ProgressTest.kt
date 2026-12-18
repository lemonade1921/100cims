package io.github.lemonade1921.centcims

import io.github.lemonade1921.centcims.data.Ascent
import io.github.lemonade1921.centcims.data.Restriction
import io.github.lemonade1921.centcims.data.Summit
import io.github.lemonade1921.centcims.data.computeProgress
import io.github.lemonade1921.centcims.data.decodeAscents
import io.github.lemonade1921.centcims.data.encodeAscents
import io.github.lemonade1921.centcims.data.foldForSearch
import io.github.lemonade1921.centcims.data.restrictions
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate

class ProgressTest {
    private val summits = Json.decodeFromString<List<Summit>>(File("src/main/assets/summits.json").readText())
    private val essential = summits.filter { it.essential }
    private val other = summits.filterNot { it.essential }
    private val day = LocalDate.of(2025, 5, 1)
    private fun List<Summit>.climbed(date: LocalDate = day) = map { Ascent(it.id, date) }

    @Test fun `bundled list matches the official numbers`() {
        assertEquals(522, summits.size)
        assertEquals(150, essential.size)
        assertEquals(522, summits.map { it.id }.toSet().size)
        summits.forEach {
            assertTrue("${it.id} is outside the map", it.lat in 40.45..42.95 && it.lon in 0.08..3.42)
            assertTrue(it.id, it.altitude in 40..3200 && it.comarques.isNotEmpty())
        }
        assertTrue(summits.map { it.id }.containsAll(restrictions.keys))
    }

    @Test fun `non essentials wait until 100 essentials are done`() {
        val p = computeProgress(summits, essential.take(99).climbed() + other.take(150).climbed())
        assertEquals(0, p.stagesDone)
        assertEquals(99, p.stageCount)
        assertEquals(150, p.onHold)
        val q = computeProgress(summits, essential.take(100).climbed() + other.take(150).climbed())
        assertEquals(2, q.stagesDone)
        assertEquals(50, q.stageCount)
        assertEquals(0, q.onHold)
    }

    @Test fun `non essentials climbed before July 2019 count towards the first 100`() {
        val old = LocalDate.of(2019, 6, 30)
        assertEquals(1, computeProgress(summits, other.take(100).climbed(old)).stagesDone)
        assertEquals(0, computeProgress(summits, other.take(100).climbed(old.plusDays(1))).stagesDone)
    }

    @Test fun `repeats count once and ascents before the challenge do not count`() {
        val s = essential.take(1)
        assertEquals(1, computeProgress(summits, s.climbed() + s.climbed(day.plusDays(3))).done.size)
        assertEquals(0, computeProgress(summits, s.climbed(LocalDate.of(2006, 6, 30))).done.size)
    }

    @Test fun `all summits stop at five hundreds`() {
        val p = computeProgress(summits, summits.climbed())
        assertEquals(5, p.stagesDone)
        assertEquals(100, p.stageCount)
    }

    @Test fun `seasonal restriction runs across new year`() {
        val roi = restrictions.getValue("roc-roi") as Restriction.Seasonal
        assertTrue(roi.appliesOn(LocalDate.of(2026, 12, 19)))
        assertTrue(roi.appliesOn(LocalDate.of(2026, 6, 1)))
        assertFalse(roi.appliesOn(LocalDate.of(2026, 6, 2)))
    }

    @Test fun `export reads back and other files are refused`() {
        val list = listOf(Ascent("roc-roi", day, "Boira al cim"))
        assertEquals(list, decodeAscents(encodeAscents(list)))
        listOf("", "{}", "[]", """{"format":"other","ascents":[]}""", encodeAscents(list).replace("2025-05-01", "x"))
            .forEach { assertThrows(IllegalArgumentException::class.java) { decodeAscents(it) } }
    }

    @Test fun `search ignores accents`() = assertEquals("valles oriental", "Vallès Oriental".foldForSearch())
}
