package app.setmate

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

// Checks the Kotlin logic gives the same answers as the web app.
class LogicTest {
    @Test fun targetsMatchWebApp() {
        // 28-year-old man, 180 cm, 80 kg, strength 4x a week, desk job, build muscle:
        // the web app shows 2720 kcal, 144 g protein, 352 g carbs, 82 g fat
        val t = targets("m", 28.0, 180.0, 80.0, "strength", 4, "desk", "gain")!!
        assertEquals(2720, t.kcal)
        assertEquals(144, t.p)
        assertEquals(352, t.c)
        assertEquals(82, t.f)
        assertEquals(1790, t.bmr)
        assertNull(targets("", 28.0, 180.0, 80.0, "strength", 4, "desk", "gain"))
    }

    @Test fun searchWordsFindAnyWordStart() {
        val kw = searchWords("ana_lifts", "Ana Pop")
        assertTrue("pop" in kw)
        assertTrue("lifts" in kw)
        assertTrue("ana_l" in kw)
        assertTrue(kw.none { it.length < 2 })
    }

    @Test fun colourMatchesWebApp() {
        // same hash as JS: [...id].reduce((h, ch) => (h * 31 + ch.charCodeAt(0)) >>> 0, 7) % 7
        var h = 7L
        for (ch in "abc") h = (h * 31 + ch.code) and 0xFFFFFFFFL
        assertEquals(listOf("#8B5CF6", "#2F855A", "#E0527A", "#3B82C4", "#E08A1E", "#1F9D8A", "#7C3AED")[(h % 7).toInt()], colorFor("abc"))
    }

    @Test fun exercisePartsAndSuggestions() {
        assertEquals("Bench press" to "4×8", exerciseParts("Bench press 4x8"))
        assertEquals("Plank" to "", exerciseParts("Plank"))
        assertEquals("Back squat", suggest("sq").first())
        assertTrue(suggest("").isEmpty())
    }

    @Test fun portionByPieces() {
        val eggs = FOODS.first { it.n == "Eggs" }
        val p = portion(eggs, 2.0, pieces = true)
        assertEquals(143.0, p["kcal"])
        assertEquals("egg", p["unit"])
    }
}
