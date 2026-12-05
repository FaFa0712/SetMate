package app.setmate

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The shared logic both apps run on. Expected values for targets, colours and
 * challenges come from the previous JavaScript app (public/app.js), so people
 * moving to the Kotlin app see exactly the same numbers and the same weekly
 * challenge as their buddies.
 */
class LogicTest {
    private class Case(
        val sex: String, val age: Double, val h: Double, val w: Double,
        val type: String, val days: Int, val life: String, val goal: String, val want: Targets,
    )

    @Test
    fun targetsMatchThePreviousApp() {
        for (c in TARGET_CASES) {
            assertEquals(c.want, targets(c.sex, c.age, c.h, c.w, c.type, c.days, c.life, c.goal), "${c.sex} ${c.age} ${c.h} ${c.w} ${c.type} ${c.days} ${c.life} ${c.goal}")
        }
    }

    @Test
    fun targetsNeedEverything() {
        assertNull(targets("", 30.0, 180.0, 80.0, "strength", 3, "desk", "maintain"))
        assertNull(targets("m", 0.0, 180.0, 80.0, "strength", 3, "desk", "maintain"))
        assertNull(targets("m", 30.0, 0.0, 80.0, "strength", 3, "desk", "maintain"))
        assertNull(targets("f", 30.0, 170.0, 0.0, "strength", 3, "desk", "maintain"))
    }

    @Test
    fun coloursAndChallengesMatchThePreviousApp() {
        assertEquals("#7C3AED", colorFor("Xa4jEdBxlmqNxNDYZazT3SKxnFzb"))
        assertEquals("#7C3AED", colorFor("pr448uMUvOPQSERKA36OFFutSkPx"))
        assertEquals("#2F855A", colorFor("6r7wIX5N3pEczXMFz7Gb7SvKn5Qi"))
        assertEquals("#7C3AED", colorFor("a"))
        assertEquals("#8B5CF6", colorFor(""))
        assertEquals("#2F855A", colorFor("zzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzz"))
        assertEquals(CHALLENGES[5], challengeFor("Xa4jEdBxlmqNxNDYZazT3SKxnFzb", "2026-11-30"))
        assertEquals(CHALLENGES[6], challengeFor("Xa4jEdBxlmqNxNDYZazT3SKxnFzb", "2026-12-07"))
        assertEquals(CHALLENGES[4], challengeFor("Xa4jEdBxlmqNxNDYZazT3SKxnFzb", "2027-01-04"))
        assertEquals(CHALLENGES[0], challengeFor("pr448uMUvOPQSERKA36OFFutSkPx", "2026-11-30"))
        assertEquals(CHALLENGES[1], challengeFor("pr448uMUvOPQSERKA36OFFutSkPx", "2026-12-07"))
        assertEquals(CHALLENGES[7], challengeFor("pr448uMUvOPQSERKA36OFFutSkPx", "2027-01-04"))
        assertEquals(CHALLENGES[0], challengeFor("6r7wIX5N3pEczXMFz7Gb7SvKn5Qi", "2026-11-30"))
        assertEquals(CHALLENGES[1], challengeFor("6r7wIX5N3pEczXMFz7Gb7SvKn5Qi", "2026-12-07"))
        assertEquals(CHALLENGES[7], challengeFor("6r7wIX5N3pEczXMFz7Gb7SvKn5Qi", "2027-01-04"))
        assertEquals(CHALLENGES[5], challengeFor("a", "2026-11-30"))
        assertEquals(CHALLENGES[6], challengeFor("a", "2026-12-07"))
        assertEquals(CHALLENGES[4], challengeFor("a", "2027-01-04"))
        assertEquals(CHALLENGES[2], challengeFor("", "2026-11-30"))
        assertEquals(CHALLENGES[3], challengeFor("", "2026-12-07"))
        assertEquals(CHALLENGES[1], challengeFor("", "2027-01-04"))
        assertEquals(CHALLENGES[2], challengeFor("zzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzz", "2026-11-30"))
        assertEquals(CHALLENGES[3], challengeFor("zzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzz", "2026-12-07"))
        assertEquals(CHALLENGES[1], challengeFor("zzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzz", "2027-01-04"))
    }

    @Test
    fun calendarMaths() {
        assertEquals("1970-01-01", isoDay(0))
        assertEquals("2026-12-05", isoDay(daysFromCivil(2026, 12, 5)))
        assertEquals("2024-02-29", isoDay(epochDay("2024-02-28")!! + 1))
        assertEquals("2025-03-01", isoDay(epochDay("2025-02-28")!! + 1))
        assertEquals("2027-01-01", isoDay(epochDay("2026-12-31")!! + 1))
        assertEquals("1969-12-31", isoDay(-1))
        assertNull(epochDay("2026-12"))
        assertNull(epochDay("hello"))
        // Monday is 0: 2026-11-30 was a Monday, 2026-12-06 a Sunday
        assertEquals(0, weekday(epochDay("2026-11-30")!!))
        assertEquals(5, weekday(epochDay("2026-12-05")!!))
        assertEquals(6, weekday(epochDay("2026-12-06")!!))
        assertEquals(3, weekday(0)) // 1 January 1970 was a Thursday
        for (d in -800L..800L) assertEquals(d, epochDay(isoDay(d)))
    }

    @Test
    fun searchFindsPeopleByAnyWordWithOrWithoutAccents() {
        assertTrue(matchesSearch("pop", "ana_lifts", "Ana Pop"))
        assertTrue(matchesSearch("lifts", "ana_lifts", ""))
        assertTrue(matchesSearch("@Ana_Lifts", "ana_lifts", ""))
        assertTrue(matchesSearch("stefan", "robert", "Ștefan Bălan"))
        assertTrue(matchesSearch("ȘTEFAN bal", "robert", "Ștefan Bălan"))
        assertTrue(matchesSearch("mihai", "Mihai_Power", ""))
        assertFalse(matchesSearch("power lifts", "Mihai_Power", ""))
        assertFalse(matchesSearch("   ", "ana_lifts", "Ana"))
        assertFalse(matchesSearch("xyz", "ana_lifts", "Ana Pop"))
    }

    @Test
    fun searchWordsCoverWhatPeopleType() {
        val kw = searchWords("Robert.CoaieDeFier", "Ștefan Bălan")
        for (typed in listOf("ro", "robert", "coaie", "coaiedefier", "st", "stefan", "ștefan", "bal", "bălan", "robert.coaiedefier".take(15))) {
            assertTrue(typed in kw, "missing $typed")
        }
        assertTrue(kw.size <= 120)
        assertTrue(kw.all { it.length in 2..15 })
        assertEquals("stefan balan", fold("ștefan bălan"))
        assertEquals("plain", fold("plain"))
    }

    @Test
    fun publicCardHasNoPrivateData() {
        val card = publicCard("Ana_Lifts", "  Ana Pop  ", "uid123", "2026-11-30")
        assertEquals(setOf("u", "ul", "n", "nl", "kw", "c", "chW"), card.keys)
        assertEquals("ana_lifts", card["ul"])
        assertEquals("Ana Pop", card["n"])
        assertEquals("ana pop", card["nl"])
        assertEquals(colorFor("uid123"), card["c"])
        assertEquals(40, (publicCard("a_b", "x".repeat(60), "id")["n"] as String).length)
    }

    @Test
    fun usernames() {
        assertEquals("Maya_Lifts", cleanUsername(" @Maya_Lifts ").getOrNull())
        assertEquals("a.b", cleanUsername("a.b").getOrNull())
        assertTrue(cleanUsername("ab").isFailure)
        assertTrue(cleanUsername("has space").isFailure)
        assertTrue(cleanUsername("ștefan").isFailure)
        assertTrue(cleanUsername("x".repeat(25)).isFailure)
    }

    @Test
    fun exercises() {
        assertEquals("Bench press" to "4×8", exerciseParts("Bench press 4x8"))
        assertEquals("Bench press" to "4×8", exerciseParts("Bench press 4 × 8"))
        assertEquals("Plank" to "3×60s", exerciseParts("Plank 3x60s"))
        assertEquals("Plank" to "", exerciseParts("Plank"))
        assertEquals("Bench press", cleanExercise("Bench press 4x8"))
        assertEquals("Bench press 4×8", exerciseLine("Bench press", "4", "8"))
        assertEquals("Bench press", exerciseLine("Bench press", "", "8"))
        assertEquals("Bench press", exerciseLine("Bench press", "0", "8"))
        // 4 + 3 + 3 (no sets given counts as 3) = 10 sets, 25 minutes
        assertEquals(25, workoutMinutes(listOf("Squat 4x5", "Lunge", "Plank 3x60s")))
        assertEquals(10, workoutMinutes(listOf("Plank")))
        assertEquals("romanian-deadlift", slug("Romanian deadlift"))
        assertEquals("t-bar-row", slug("T-bar row!"))
        assertTrue(suggestExercises("").isEmpty())
        assertTrue(suggestExercises("bench").first().lowercase().startsWith("bench"))
        assertTrue(suggestExercises("press").size <= 6)
    }

    @Test
    fun records() {
        assertEquals("100 kg × 5", prText(100.0, 5, 0))
        assertEquals("82.5 kg", prText(82.5, 0, 0))
        assertEquals("12 reps", prText(0.0, 12, 0))
        assertEquals("1:35", prText(0.0, 0, 95))
        assertEquals("0:05", mmss(5))
        // a heavier single beats lighter reps only when the estimated max is higher
        assertTrue(prScore(100.0, 5, 0) > prScore(105.0, 1, 0))
        assertTrue(prScore(120.0, 1, 0) > prScore(100.0, 5, 0))
    }

    @Test
    fun numbers() {
        assertEquals(80.5, num("80,5"))
        assertEquals(80.0, num(80L))
        assertEquals(0.0, num("abc"))
        assertEquals(0.0, num(null))
        assertEquals("2", fmt1(2.0))
        assertEquals("2.5", fmt1(2.46))
        assertEquals(3, jsRound(2.5))
        assertEquals(-2, jsRound(-2.5)) // like Math.round in the browser
        assertEquals(0.3, r1(0.25))
    }

    @Test
    fun foodPortions() {
        val egg = FOODS.first { it.pc != null }
        val one = portion(egg, 1.0, pieces = true)
        val grams = portion(egg, egg.pc!!.toDouble(), pieces = false)
        assertEquals(one.kcal, grams.kcal)
        assertEquals(egg.pn, one.unit)
        assertEquals(egg.u, grams.unit)
        val hundred = portion(egg, 100.0, pieces = false)
        assertEquals(r1(egg.kcal), hundred.kcal)
        assertEquals(r1(egg.p), hundred.protein)
    }

    private companion object {
        val TARGET_CASES = listOf(
        Case("m", 60.0, 192.0, 100.5, "cardio", 1, "feet", "perf", Targets(1910, 2600, 2730, 161, 337, 82)),
        Case("f", 60.0, 186.0, 68.5, "hiit", 7, "desk", "perf", Targets(1387, 2290, 2410, 110, 331, 72)),
        Case("m", 32.0, 198.5, 129.0, "mixed", 6, "active", "maintain", Targets(2376, 4110, 4110, 206, 545, 123)),
        Case("f", 17.0, 158.0, 130.5, "strength", 4, "feet", "gain", Targets(2047, 3030, 3330, 235, 373, 100)),
        Case("m", 56.0, 189.0, 135.5, "strength", 6, "feet", "gain", Targets(2261, 3550, 3910, 244, 470, 117)),
        Case("f", 69.0, 160.5, 96.5, "cardio", 2, "active", "lose", Targets(1462, 2220, 1780, 212, 103, 58)),
        Case("m", 54.0, 191.0, 134.0, "mixed", 5, "desk", "maintain", Targets(2269, 3350, 3350, 214, 396, 101)),
        Case("f", 73.0, 208.5, 135.5, "strength", 3, "desk", "lose", Targets(2132, 2850, 2280, 298, 90, 81)),
        Case("m", 37.0, 177.0, 88.5, "strength", 3, "desk", "lose", Targets(1811, 2420, 1930, 195, 157, 58)),
        Case("f", 63.0, 170.0, 58.0, "endurance", 4, "feet", "lose", Targets(1167, 1870, 1490, 128, 164, 36)),
        Case("m", 41.0, 156.5, 77.0, "endurance", 3, "feet", "maintain", Targets(1548, 2360, 2360, 123, 337, 58)),
        Case("f", 20.0, 206.0, 109.5, "mixed", 1, "active", "gain", Targets(2122, 3090, 3400, 197, 424, 102)),
        Case("m", 65.0, 185.0, 78.5, "mixed", 4, "active", "maintain", Targets(1621, 2630, 2630, 126, 354, 79)),
        Case("f", 60.0, 175.5, 48.0, "strength", 4, "active", "maintain", Targets(1116, 1760, 1760, 77, 244, 53)),
        Case("m", 75.0, 182.0, 100.0, "mixed", 4, "desk", "perf", Targets(1768, 2510, 2640, 160, 322, 79)),
        Case("f", 35.0, 209.0, 65.0, "hiit", 3, "desk", "lose", Targets(1620, 2260, 1810, 143, 188, 54)),
        Case("m", 18.0, 178.0, 114.5, "endurance", 6, "active", "maintain", Targets(2173, 4020, 4020, 183, 602, 98)),
        Case("f", 30.0, 152.0, 66.0, "mixed", 2, "desk", "lose", Targets(1299, 1700, 1360, 145, 103, 41)),
        Case("m", 16.0, 197.5, 142.5, "strength", 5, "desk", "maintain", Targets(2584, 3680, 3680, 228, 445, 110)),
        Case("f", 39.0, 178.0, 121.0, "strength", 5, "active", "maintain", Targets(1967, 3200, 3200, 194, 390, 96)),
        Case("m", 66.0, 204.0, 44.5, "cardio", 7, "desk", "gain", Targets(1395, 2260, 2490, 80, 374, 75)),
        Case("f", 68.0, 198.0, 43.5, "cardio", 3, "feet", "perf", Targets(1172, 1730, 1820, 70, 261, 55)),
        Case("m", 54.0, 199.0, 117.5, "strength", 6, "feet", "gain", Targets(2154, 3380, 3720, 212, 466, 112)),
        Case("f", 25.0, 141.5, 122.5, "cardio", 2, "desk", "lose", Targets(1823, 2410, 1930, 270, 46, 74)),
        Case("m", 14.0, 150.0, 127.5, "endurance", 3, "desk", "lose", Targets(2148, 3060, 2450, 281, 158, 77)),
        Case("f", 68.0, 186.0, 38.5, "endurance", 1, "feet", "gain", Targets(1047, 1440, 1580, 69, 238, 39)),
        Case("m", 63.0, 188.0, 49.5, "hiit", 3, "feet", "lose", Targets(1360, 2030, 1630, 109, 188, 49)),
        Case("f", 70.0, 170.0, 52.0, "endurance", 1, "desk", "gain", Targets(1072, 1370, 1500, 94, 198, 37)),
        Case("m", 34.0, 180.0, 153.5, "mixed", 1, "feet", "gain", Targets(2495, 3380, 3720, 276, 402, 112)),
        Case("f", 26.0, 183.5, 69.0, "cardio", 3, "desk", "maintain", Targets(1546, 2130, 2130, 110, 279, 64)),
        Case("m", 21.0, 185.0, 136.5, "hiit", 7, "feet", "maintain", Targets(2421, 4250, 4250, 218, 557, 128)),
        Case("f", 39.0, 146.0, 112.0, "mixed", 2, "active", "gain", Targets(1677, 2530, 2780, 202, 306, 83)),
        Case("m", 68.0, 183.5, 114.0, "endurance", 1, "feet", "perf", Targets(1952, 2680, 2820, 160, 390, 69)),
        Case("f", 75.0, 158.0, 101.0, "strength", 4, "feet", "lose", Targets(1462, 2160, 1730, 222, 73, 61)),
        Case("m", 52.0, 183.0, 125.0, "hiit", 7, "desk", "gain", Targets(2139, 3540, 3890, 225, 484, 117)),
        Case("f", 78.0, 149.0, 85.5, "strength", 1, "active", "lose", Targets(1235, 1780, 1430, 188, 55, 51)),
        Case("m", 35.0, 164.0, 87.5, "hiit", 1, "feet", "perf", Targets(1730, 2360, 2480, 140, 314, 74)),
        Case("f", 64.0, 203.5, 73.5, "cardio", 2, "desk", "gain", Targets(1526, 2010, 2220, 132, 272, 67)),
        Case("m", 77.0, 157.0, 141.0, "mixed", 3, "desk", "maintain", Targets(2011, 2750, 2750, 226, 270, 85)),
        Case("f", 58.0, 149.0, 107.5, "cardio", 6, "active", "lose", Targets(1555, 2740, 2190, 237, 162, 66)),
        Case("m", 71.0, 146.0, 78.0, "strength", 5, "desk", "perf", Targets(1343, 1910, 2010, 125, 243, 60)),
        Case("f", 22.0, 204.0, 42.0, "hiit", 3, "feet", "maintain", Targets(1424, 2130, 2130, 67, 322, 64)),
        Case("m", 55.0, 192.0, 114.0, "strength", 7, "active", "maintain", Targets(2070, 3550, 3550, 182, 465, 107)),
        Case("f", 17.0, 161.0, 84.5, "cardio", 6, "active", "lose", Targets(1605, 2830, 2260, 186, 226, 68)),
        Case("m", 66.0, 201.5, 78.0, "cardio", 6, "active", "perf", Targets(1714, 3020, 3170, 125, 454, 95)),
        Case("f", 44.0, 169.5, 115.0, "hiit", 3, "active", "maintain", Targets(1828, 2920, 2920, 184, 348, 88)),
        Case("m", 21.0, 169.0, 142.5, "endurance", 1, "active", "perf", Targets(2381, 3510, 3690, 200, 520, 90)),
        Case("f", 58.0, 146.0, 75.0, "mixed", 7, "active", "perf", Targets(1212, 2160, 2270, 120, 295, 68)),
        Case("m", 30.0, 163.5, 109.0, "mixed", 7, "active", "maintain", Targets(1967, 3510, 3510, 174, 467, 105)),
        Case("f", 66.0, 162.0, 140.0, "hiit", 3, "desk", "perf", Targets(1922, 2680, 2810, 224, 290, 84)),
        Case("m", 77.0, 160.0, 72.0, "cardio", 7, "desk", "lose", Targets(1340, 2170, 1740, 158, 160, 52)),
        Case("f", 48.0, 199.0, 62.0, "endurance", 1, "feet", "maintain", Targets(1463, 2010, 2010, 99, 293, 49)),
        Case("m", 26.0, 164.5, 66.5, "cardio", 2, "feet", "lose", Targets(1568, 2230, 1780, 146, 180, 53)),
        Case("f", 75.0, 169.0, 91.0, "mixed", 6, "desk", "lose", Targets(1430, 2190, 1750, 200, 114, 55)),
        Case("m", 63.0, 178.0, 101.0, "hiit", 6, "active", "perf", Targets(1813, 3240, 3410, 162, 461, 102)),
        Case("f", 26.0, 159.5, 148.0, "mixed", 2, "active", "maintain", Targets(2186, 3300, 3300, 237, 365, 99)),
        Case("m", 27.0, 187.0, 130.0, "cardio", 1, "desk", "maintain", Targets(2339, 2950, 2950, 208, 329, 89)),
        Case("f", 63.0, 166.0, 142.0, "strength", 3, "desk", "perf", Targets(1982, 2650, 2780, 227, 277, 85)),
        Case("m", 63.0, 194.0, 101.0, "mixed", 5, "desk", "perf", Targets(1913, 2820, 2960, 162, 378, 89)),
        Case("f", 76.0, 194.0, 146.0, "endurance", 2, "feet", "perf", Targets(2132, 3090, 3250, 204, 411, 88)),
        Case("m", 50.0, 209.5, 80.0, "endurance", 3, "feet", "perf", Targets(1864, 2840, 2990, 112, 471, 73)),
        Case("f", 70.0, 169.0, 111.5, "endurance", 4, "desk", "lose", Targets(1660, 2490, 1990, 245, 102, 67)),
        Case("m", 23.0, 170.5, 55.0, "hiit", 5, "feet", "perf", Targets(1506, 2450, 2570, 88, 381, 77)),
        Case("f", 73.0, 147.5, 119.0, "endurance", 6, "active", "gain", Targets(1586, 2930, 3230, 214, 416, 79)),
        Case("m", 52.0, 195.0, 112.0, "cardio", 4, "feet", "gain", Targets(2084, 3210, 3530, 202, 442, 106)),
        Case("f", 45.0, 159.5, 94.5, "hiit", 4, "desk", "gain", Targets(1556, 2270, 2500, 170, 286, 75)),
        Case("m", 73.0, 172.0, 38.0, "strength", 4, "desk", "gain", Targets(1095, 1510, 1660, 68, 235, 50)),
        Case("f", 35.0, 175.0, 86.0, "hiit", 5, "feet", "perf", Targets(1618, 2630, 2760, 138, 365, 83)),
        Case("m", 26.0, 151.0, 55.0, "cardio", 4, "active", "gain", Targets(1369, 2240, 2470, 99, 352, 74)),
        Case("f", 38.0, 148.0, 101.0, "mixed", 4, "active", "lose", Targets(1584, 2570, 2050, 222, 151, 62)),
        Case("m", 56.0, 195.5, 137.5, "hiit", 6, "feet", "lose", Targets(2322, 3920, 3170, 303, 276, 95)),
        Case("f", 59.0, 206.5, 41.0, "mixed", 1, "desk", "maintain", Targets(1245, 1560, 1560, 66, 218, 47)),
        Case("m", 15.0, 179.0, 52.0, "strength", 7, "feet", "lose", Targets(1569, 2530, 2030, 114, 256, 61)),
        Case("f", 66.0, 173.5, 127.0, "endurance", 1, "feet", "perf", Targets(1863, 2560, 2690, 178, 324, 76)),
        Case("m", 19.0, 182.0, 65.0, "mixed", 3, "desk", "lose", Targets(1698, 2320, 1850, 143, 194, 56)),
        Case("f", 78.0, 149.0, 71.0, "cardio", 1, "active", "perf", Targets(1090, 1590, 1670, 114, 191, 50)),
        Case("m", 64.0, 158.0, 90.0, "endurance", 4, "feet", "perf", Targets(1573, 2520, 2640, 126, 388, 65)),
        Case("f", 74.0, 207.0, 152.0, "strength", 7, "feet", "lose", Targets(2283, 3690, 2950, 334, 199, 91)),
        Case("m", 26.0, 165.5, 130.0, "strength", 5, "feet", "perf", Targets(2209, 3370, 3540, 208, 439, 106)),
        Case("f", 72.0, 151.5, 50.0, "endurance", 4, "desk", "perf", Targets(926, 1390, 1460, 70, 214, 36)),
        Case("m", 74.0, 143.5, 46.0, "cardio", 3, "active", "maintain", Targets(992, 1570, 1570, 74, 213, 47)),
        Case("f", 14.0, 160.0, 130.5, "endurance", 7, "desk", "maintain", Targets(2074, 3580, 3580, 209, 488, 88)),
        Case("m", 21.0, 196.5, 86.5, "cardio", 1, "active", "maintain", Targets(1993, 2910, 2910, 138, 394, 87)),
        Case("f", 18.0, 145.5, 144.0, "strength", 6, "feet", "perf", Targets(2098, 3290, 3460, 230, 401, 104)),
        Case("m", 23.0, 193.0, 56.0, "hiit", 1, "active", "perf", Targets(1656, 2430, 2550, 90, 374, 77)),
        Case("f", 33.0, 195.0, 86.0, "endurance", 7, "active", "perf", Targets(1753, 3370, 3540, 120, 569, 87)),
        Case("m", 40.0, 185.0, 135.5, "endurance", 1, "feet", "gain", Targets(2316, 3180, 3500, 244, 438, 86)),
        Case("f", 29.0, 176.0, 122.0, "mixed", 2, "desk", "lose", Targets(2014, 2640, 2110, 268, 95, 73)),
        Case("m", 20.0, 204.5, 62.0, "strength", 3, "feet", "perf", Targets(1803, 2590, 2720, 99, 397, 82)),
        Case("f", 15.0, 191.5, 79.0, "strength", 6, "feet", "perf", Targets(1751, 2750, 2890, 126, 401, 87)),
        Case("m", 16.0, 172.0, 132.0, "cardio", 5, "active", "maintain", Targets(2320, 3940, 3940, 211, 509, 118)),
        Case("f", 65.0, 162.0, 154.5, "mixed", 2, "active", "lose", Targets(2072, 3130, 2500, 340, 76, 93)),
        Case("m", 75.0, 145.0, 57.0, "strength", 7, "active", "gain", Targets(1106, 1900, 2090, 103, 278, 63)),
        Case("f", 50.0, 181.5, 146.0, "mixed", 6, "active", "perf", Targets(2183, 3780, 3970, 234, 491, 119)),
        Case("m", 58.0, 209.0, 46.0, "cardio", 4, "active", "perf", Targets(1481, 2430, 2550, 74, 390, 77)),
        Case("f", 57.0, 189.0, 66.5, "strength", 7, "feet", "perf", Targets(1400, 2260, 2370, 106, 327, 71)),
        Case("m", 27.0, 142.5, 64.5, "endurance", 3, "desk", "perf", Targets(1406, 2000, 2100, 90, 320, 51)),
        Case("f", 50.0, 201.5, 54.5, "strength", 1, "desk", "maintain", Targets(1393, 1730, 1730, 87, 229, 52)),
        Case("m", 27.0, 157.0, 96.5, "cardio", 1, "desk", "maintain", Targets(1816, 2290, 2290, 154, 263, 69)),
        Case("f", 20.0, 172.5, 151.5, "strength", 5, "desk", "lose", Targets(2332, 3320, 2660, 333, 127, 91)),
        Case("m", 34.0, 163.5, 117.0, "strength", 2, "desk", "lose", Targets(2027, 2610, 2090, 257, 108, 70)),
        Case("f", 23.0, 168.5, 115.5, "hiit", 6, "active", "gain", Targets(1932, 3460, 3800, 208, 486, 114)),
        Case("m", 19.0, 195.0, 49.0, "mixed", 1, "desk", "gain", Targets(1619, 2030, 2230, 88, 319, 67)),
        Case("f", 15.0, 193.0, 147.5, "cardio", 2, "active", "lose", Targets(2445, 3720, 2970, 325, 217, 89)),
        Case("m", 20.0, 195.0, 60.0, "hiit", 3, "desk", "lose", Targets(1724, 2400, 1920, 132, 218, 58)),
        Case("f", 51.0, 203.5, 80.0, "mixed", 2, "desk", "perf", Targets(1656, 2170, 2280, 128, 289, 68)),
        Case("m", 37.0, 192.0, 46.0, "mixed", 6, "active", "maintain", Targets(1480, 2560, 2560, 74, 393, 77)),
        Case("f", 17.0, 144.0, 44.5, "strength", 5, "desk", "gain", Targets(1099, 1570, 1720, 80, 233, 52)),
        Case("m", 31.0, 181.0, 89.0, "endurance", 4, "feet", "gain", Targets(1871, 2990, 3290, 160, 483, 80)),
        Case("f", 79.0, 183.5, 107.0, "hiit", 2, "desk", "gain", Targets(1661, 2210, 2430, 193, 250, 73)),
        Case("m", 33.0, 178.5, 150.5, "strength", 3, "active", "lose", Targets(2461, 3780, 3030, 331, 222, 91)),
        Case("f", 61.0, 200.5, 54.5, "endurance", 5, "active", "gain", Targets(1332, 2360, 2600, 98, 408, 64)),
        Case("m", 79.0, 145.0, 114.0, "strength", 5, "feet", "lose", Targets(1656, 2530, 2020, 251, 101, 68)),
        Case("f", 44.0, 147.0, 43.5, "endurance", 2, "feet", "maintain", Targets(973, 1410, 1410, 70, 206, 34)),
        Case("m", 69.0, 203.0, 156.0, "strength", 4, "feet", "lose", Targets(2489, 3680, 2950, 343, 183, 94)),
        Case("f", 68.0, 155.0, 87.5, "mixed", 6, "active", "gain", Targets(1343, 2320, 2560, 158, 309, 77)),
        Case("m", 49.0, 165.0, 53.0, "strength", 4, "feet", "gain", Targets(1321, 1960, 2150, 95, 296, 65)),
        Case("f", 63.0, 170.0, 105.0, "hiit", 1, "desk", "maintain", Targets(1637, 2070, 2070, 168, 208, 63)),
        Case("m", 29.0, 202.5, 113.0, "mixed", 2, "feet", "maintain", Targets(2256, 3180, 3180, 181, 400, 95)),
        Case("f", 16.0, 154.0, 124.5, "cardio", 6, "feet", "gain", Targets(1967, 3260, 3590, 224, 431, 108)),
        Case("m", 44.0, 188.0, 43.5, "endurance", 7, "feet", "perf", Targets(1395, 2550, 2670, 61, 460, 65)),
        Case("f", 50.0, 144.0, 116.5, "hiit", 2, "active", "perf", Targets(1654, 2530, 2660, 186, 299, 80)),
        Case("m", 54.0, 154.0, 52.5, "endurance", 4, "desk", "maintain", Targets(1223, 1830, 1830, 84, 272, 45)),
        Case("f", 42.0, 190.5, 135.5, "cardio", 3, "desk", "perf", Targets(2175, 3000, 3150, 217, 357, 95)),
        Case("m", 75.0, 156.5, 118.5, "cardio", 3, "active", "maintain", Targets(1793, 2830, 2830, 190, 326, 85)),
        Case("f", 58.0, 144.0, 136.0, "hiit", 2, "feet", "gain", Targets(1809, 2590, 2850, 245, 274, 86)),
        Case("m", 57.0, 200.0, 63.5, "cardio", 4, "active", "perf", Targets(1605, 2630, 2760, 102, 401, 83)),
        Case("f", 52.0, 163.5, 116.5, "hiit", 2, "desk", "lose", Targets(1766, 2350, 1880, 256, 57, 70)),
        Case("m", 46.0, 188.0, 74.0, "mixed", 6, "desk", "lose", Targets(1690, 2590, 2070, 163, 215, 62)),
        Case("f", 62.0, 143.5, 136.0, "mixed", 5, "active", "lose", Targets(1786, 2990, 2390, 299, 114, 82)),
        Case("m", 55.0, 153.0, 109.0, "strength", 7, "feet", "lose", Targets(1776, 2870, 2290, 240, 177, 69)),
        Case("f", 67.0, 163.5, 119.0, "endurance", 1, "active", "lose", Targets(1716, 2530, 2020, 262, 83, 71)),
        Case("m", 49.0, 167.0, 91.0, "strength", 2, "feet", "maintain", Targets(1714, 2380, 2380, 146, 289, 71)),
        Case("f", 70.0, 159.0, 73.5, "strength", 1, "active", "perf", Targets(1218, 1760, 1850, 118, 219, 56)),
        Case("m", 23.0, 160.0, 154.0, "hiit", 4, "feet", "maintain", Targets(2430, 3790, 3790, 246, 445, 114)),
        Case("f", 50.0, 150.0, 128.5, "endurance", 7, "feet", "lose", Targets(1812, 3310, 2640, 283, 204, 77)),
        Case("m", 60.0, 141.0, 76.5, "hiit", 1, "desk", "lose", Targets(1351, 1710, 1500, 168, 104, 46)),
        Case("f", 53.0, 188.0, 136.0, "hiit", 2, "desk", "lose", Targets(2109, 2800, 2240, 299, 77, 82)),
        Case("m", 75.0, 184.0, 76.0, "strength", 1, "desk", "maintain", Targets(1540, 1920, 1920, 122, 228, 58)),
        Case("f", 56.0, 155.0, 157.0, "cardio", 6, "desk", "gain", Targets(2098, 3270, 3600, 283, 374, 108)),
        Case("m", 50.0, 158.0, 114.5, "endurance", 7, "desk", "lose", Targets(1888, 3260, 2600, 252, 243, 69)),
        Case("f", 32.0, 147.0, 75.5, "cardio", 1, "active", "perf", Targets(1353, 1980, 2070, 121, 257, 62)),
        Case("m", 74.0, 162.5, 78.5, "strength", 4, "desk", "perf", Targets(1436, 1980, 2080, 126, 255, 62)),
        Case("f", 42.0, 185.0, 64.0, "cardio", 3, "feet", "lose", Targets(1425, 2110, 1690, 141, 167, 51)),
        Case("m", 34.0, 186.5, 53.5, "endurance", 1, "desk", "lose", Targets(1536, 1960, 1570, 118, 189, 38)),
        Case("f", 45.0, 195.0, 43.5, "strength", 2, "active", "gain", Targets(1268, 1890, 2080, 78, 303, 62)),
        Case("m", 54.0, 171.0, 121.5, "mixed", 2, "active", "lose", Targets(2019, 3050, 2440, 267, 179, 73)),
        Case("f", 43.0, 154.0, 76.0, "strength", 7, "feet", "gain", Targets(1347, 2170, 2390, 137, 299, 72)),
        Case("m", 52.0, 155.0, 130.0, "hiit", 7, "active", "perf", Targets(2014, 3740, 3920, 208, 507, 118)),
        Case("f", 52.0, 187.5, 42.0, "endurance", 2, "active", "perf", Targets(1171, 1810, 1910, 59, 313, 47)),
        Case("m", 14.0, 174.5, 38.0, "cardio", 3, "active", "maintain", Targets(1406, 2220, 2220, 61, 343, 67)),
        Case("f", 64.0, 204.0, 128.0, "hiit", 1, "desk", "gain", Targets(2074, 2620, 2890, 230, 297, 87)),
        Case("m", 48.0, 141.5, 79.5, "cardio", 5, "feet", "maintain", Targets(1444, 2310, 2310, 127, 295, 69)),
        Case("f", 49.0, 198.0, 128.5, "strength", 3, "feet", "perf", Targets(2117, 3040, 3190, 206, 376, 96)),
        Case("m", 46.0, 185.0, 96.0, "hiit", 3, "active", "lose", Targets(1891, 3020, 2410, 211, 230, 72)),
        Case("f", 31.0, 178.0, 45.0, "hiit", 1, "active", "perf", Targets(1247, 1830, 1920, 72, 278, 58)),
        Case("m", 27.0, 181.0, 141.5, "strength", 7, "active", "perf", Targets(2416, 4140, 4350, 226, 567, 131)),
        Case("f", 28.0, 151.0, 40.0, "strength", 6, "desk", "perf", Targets(1043, 1530, 1610, 64, 231, 48)),
        Case("m", 67.0, 147.0, 130.0, "endurance", 3, "desk", "perf", Targets(1889, 2690, 2830, 182, 350, 78)),
        Case("f", 62.0, 171.5, 152.5, "hiit", 3, "feet", "gain", Targets(2126, 3180, 3500, 275, 364, 105)),
        Case("m", 34.0, 172.0, 138.0, "cardio", 6, "active", "lose", Targets(2290, 4030, 3280, 304, 296, 98)),
        Case("f", 70.0, 156.0, 111.0, "hiit", 7, "feet", "lose", Targets(1574, 2760, 2210, 244, 158, 67)),
        Case("m", 23.0, 189.5, 66.0, "hiit", 1, "active", "gain", Targets(1734, 2540, 2790, 119, 390, 84)),
        Case("f", 40.0, 163.5, 116.0, "cardio", 2, "feet", "lose", Targets(1821, 2590, 2070, 255, 105, 70)),
        Case("m", 52.0, 154.0, 79.0, "endurance", 5, "desk", "lose", Targets(1498, 2360, 1890, 174, 193, 47)),
        Case("f", 78.0, 174.5, 108.5, "mixed", 7, "desk", "maintain", Targets(1625, 2580, 2580, 174, 298, 77)),
        Case("m", 67.0, 198.5, 45.0, "hiit", 3, "active", "perf", Targets(1361, 2170, 2280, 72, 345, 68)),
        Case("f", 14.0, 188.5, 103.5, "hiit", 4, "active", "lose", Targets(1982, 3290, 2630, 228, 252, 79)),
        Case("m", 65.0, 176.0, 111.5, "mixed", 5, "feet", "gain", Targets(1895, 2980, 3280, 201, 399, 98)),
        Case("f", 33.0, 200.0, 91.5, "endurance", 2, "desk", "perf", Targets(1839, 2480, 2610, 128, 381, 64)),
        Case("m", 28.0, 189.5, 134.5, "hiit", 3, "active", "maintain", Targets(2394, 3820, 3820, 215, 481, 115)),
        Case("f", 42.0, 197.0, 105.5, "cardio", 4, "active", "gain", Targets(1915, 3140, 3460, 190, 441, 104)),
        Case("m", 61.0, 158.5, 73.5, "mixed", 7, "desk", "perf", Targets(1426, 2260, 2370, 118, 315, 71)),
        Case("f", 34.0, 184.0, 109.0, "cardio", 6, "desk", "gain", Targets(1909, 2980, 3280, 196, 404, 98)),
        Case("m", 49.0, 147.5, 44.0, "strength", 4, "feet", "gain", Targets(1122, 1660, 1830, 79, 255, 55)),
        Case("f", 31.0, 147.0, 40.0, "strength", 7, "feet", "lose", Targets(1003, 1620, 1300, 88, 149, 39)),
        Case("m", 43.0, 187.0, 120.5, "hiit", 2, "feet", "maintain", Targets(2164, 3090, 3090, 193, 370, 93)),
        Case("f", 45.0, 187.5, 136.5, "mixed", 6, "desk", "maintain", Targets(2151, 3290, 3290, 218, 382, 99)),
        Case("m", 67.0, 197.0, 70.5, "strength", 4, "feet", "lose", Targets(1606, 2380, 1900, 155, 192, 57)),
        Case("f", 59.0, 166.0, 107.0, "mixed", 3, "active", "perf", Targets(1652, 2580, 2710, 171, 324, 81)),
        Case("m", 43.0, 142.0, 113.5, "cardio", 4, "desk", "perf", Targets(1813, 2610, 2740, 182, 319, 82)),
        Case("f", 62.0, 194.5, 70.0, "endurance", 4, "desk", "perf", Targets(1445, 2170, 2280, 98, 346, 56)),
        Case("m", 17.0, 169.5, 126.5, "strength", 7, "desk", "lose", Targets(2244, 3400, 2720, 278, 218, 82)),
        Case("f", 55.0, 176.0, 153.5, "hiit", 4, "desk", "gain", Targets(2199, 3210, 3530, 276, 368, 106)),
        Case("m", 40.0, 191.0, 85.5, "hiit", 7, "active", "gain", Targets(1854, 3440, 3780, 154, 537, 113)),
        Case("f", 48.0, 159.0, 85.0, "hiit", 3, "desk", "perf", Targets(1443, 2010, 2110, 136, 250, 63)),
        Case("m", 30.0, 156.0, 43.5, "strength", 7, "feet", "lose", Targets(1265, 2040, 1630, 96, 201, 49)),
        Case("f", 63.0, 165.0, 127.0, "hiit", 3, "active", "perf", Targets(1825, 2910, 3060, 203, 355, 92)),
        Case("m", 25.0, 154.5, 56.0, "mixed", 3, "active", "gain", Targets(1406, 2200, 2420, 101, 340, 73)),
        Case("f", 65.0, 168.0, 47.0, "strength", 5, "active", "lose", Targets(1034, 1680, 1340, 103, 142, 40)),
        Case("m", 51.0, 195.5, 102.0, "hiit", 2, "feet", "maintain", Targets(1992, 2850, 2850, 163, 356, 86)),
        Case("f", 46.0, 185.5, 108.5, "hiit", 3, "feet", "lose", Targets(1853, 2770, 2220, 239, 165, 67)),
        Case("m", 61.0, 173.0, 62.0, "mixed", 2, "desk", "lose", Targets(1401, 1840, 1500, 136, 138, 45)),
        Case("f", 75.0, 180.5, 72.0, "mixed", 5, "desk", "perf", Targets(1312, 1940, 2030, 115, 255, 61)),
        Case("m", 42.0, 207.0, 78.5, "cardio", 1, "desk", "lose", Targets(1874, 2360, 1890, 173, 171, 57)),
        Case("f", 48.0, 204.0, 59.0, "strength", 2, "feet", "lose", Targets(1464, 2030, 1630, 130, 167, 49)),
        Case("m", 64.0, 142.0, 107.5, "hiit", 1, "feet", "gain", Targets(1648, 2250, 2470, 194, 257, 74)),
        Case("f", 22.0, 203.0, 79.0, "strength", 4, "active", "perf", Targets(1788, 2820, 2970, 126, 416, 89)),
        Case("m", 71.0, 170.5, 91.0, "mixed", 6, "desk", "perf", Targets(1626, 2490, 2610, 146, 331, 78)),
        Case("f", 41.0, 191.0, 70.5, "cardio", 7, "desk", "maintain", Targets(1533, 2480, 2480, 113, 341, 74)),
        Case("m", 63.0, 188.0, 66.0, "hiit", 6, "desk", "maintain", Targets(1525, 2420, 2420, 106, 335, 73)),
        Case("f", 42.0, 147.0, 66.0, "cardio", 7, "desk", "maintain", Targets(1208, 1960, 1960, 106, 251, 59)),
        Case("m", 16.0, 179.5, 41.0, "strength", 1, "active", "gain", Targets(1457, 2110, 2320, 74, 349, 70)),
        Case("f", 75.0, 188.5, 119.0, "cardio", 1, "feet", "lose", Targets(1832, 2490, 1990, 262, 76, 71)),
        Case("m", 45.0, 186.5, 149.5, "endurance", 1, "active", "lose", Targets(2441, 3600, 2880, 329, 189, 90)),
        Case("f", 22.0, 178.0, 91.5, "endurance", 2, "feet", "maintain", Targets(1757, 2550, 2550, 146, 352, 62)),
        Case("m", 61.0, 165.0, 59.0, "hiit", 1, "active", "lose", Targets(1321, 1940, 1550, 130, 152, 47)),
        Case("f", 66.0, 161.0, 60.0, "mixed", 4, "active", "perf", Targets(1115, 1810, 1900, 96, 251, 57)),
        Case("m", 15.0, 193.5, 140.5, "hiit", 6, "active", "maintain", Targets(2544, 4550, 4550, 225, 604, 137)),
        Case("f", 35.0, 168.0, 96.0, "mixed", 1, "desk", "perf", Targets(1674, 2100, 2210, 154, 250, 66)),
        Case("m", 38.0, 174.0, 84.0, "hiit", 6, "feet", "maintain", Targets(1743, 2940, 2940, 134, 403, 88)),
        Case("f", 48.0, 156.5, 46.5, "mixed", 4, "active", "lose", Targets(1042, 1690, 1350, 102, 143, 41)),
        Case("m", 78.0, 167.5, 92.5, "endurance", 4, "desk", "maintain", Targets(1587, 2380, 2380, 148, 317, 58)),
        Case("f", 46.0, 144.0, 109.0, "hiit", 3, "feet", "gain", Targets(1599, 2390, 2630, 196, 284, 79)),
        Case("m", 56.0, 165.0, 84.5, "hiit", 5, "desk", "perf", Targets(1601, 2440, 2560, 135, 332, 77)),
        Case("f", 53.0, 149.0, 151.0, "endurance", 5, "active", "maintain", Targets(2015, 3580, 3580, 242, 448, 91)),
        Case("m", 59.0, 202.0, 124.0, "cardio", 2, "desk", "gain", Targets(2213, 2920, 3210, 223, 364, 96)),
        Case("f", 27.0, 207.0, 73.5, "strength", 7, "desk", "perf", Targets(1733, 2630, 2760, 118, 385, 83)),
        Case("m", 75.0, 204.5, 122.0, "endurance", 2, "active", "perf", Targets(2128, 3300, 3460, 171, 503, 85)),
        Case("f", 55.0, 190.0, 96.0, "hiit", 7, "desk", "maintain", Targets(1712, 2830, 2830, 154, 362, 85)),
        Case("m", 28.0, 186.0, 124.0, "endurance", 5, "active", "lose", Targets(2268, 4020, 3270, 273, 365, 80)),
        Case("f", 78.0, 204.0, 39.0, "strength", 7, "feet", "perf", Targets(1114, 1800, 1890, 62, 282, 57)),
        Case("m", 50.0, 161.5, 68.0, "mixed", 3, "active", "perf", Targets(1444, 2260, 2370, 109, 324, 71)),
        Case("f", 68.0, 186.5, 110.0, "strength", 1, "active", "maintain", Targets(1765, 2550, 2550, 176, 288, 77)),
        Case("m", 16.0, 203.0, 101.5, "mixed", 1, "desk", "maintain", Targets(2209, 2770, 2770, 162, 344, 83)),
        Case("f", 15.0, 169.0, 68.0, "hiit", 1, "active", "lose", Targets(1500, 2200, 1760, 150, 171, 53)),
        Case("m", 46.0, 203.0, 61.0, "mixed", 4, "feet", "gain", Targets(1654, 2510, 2770, 110, 396, 83)),
        Case("f", 23.0, 156.0, 90.5, "endurance", 1, "desk", "gain", Targets(1604, 2050, 2250, 163, 276, 55)),
        Case("m", 61.0, 180.5, 108.5, "strength", 2, "active", "gain", Targets(1913, 2850, 3140, 195, 379, 94)),
        Case("f", 22.0, 206.5, 83.0, "cardio", 1, "active", "maintain", Targets(1850, 2700, 2700, 133, 360, 81)),
        Case("m", 53.0, 178.0, 56.5, "cardio", 3, "desk", "perf", Targets(1418, 1960, 2050, 90, 283, 62)),
        Case("f", 31.0, 184.0, 133.0, "strength", 4, "active", "maintain", Targets(2164, 3420, 3420, 213, 410, 103)),
        Case("m", 76.0, 197.0, 125.5, "endurance", 1, "desk", "perf", Targets(2111, 2690, 2830, 176, 363, 75)),
        Case("f", 42.0, 178.5, 140.0, "strength", 6, "feet", "lose", Targets(2145, 3370, 2690, 308, 176, 84)),
        Case("m", 34.0, 192.0, 96.0, "endurance", 7, "active", "gain", Targets(1995, 3840, 4220, 173, 650, 103)),
        Case("f", 32.0, 146.5, 127.5, "endurance", 2, "feet", "maintain", Targets(1870, 2710, 2710, 204, 300, 77)),
        Case("m", 55.0, 157.0, 90.5, "hiit", 2, "active", "perf", Targets(1616, 2470, 2600, 145, 330, 78)),
        Case("f", 29.0, 183.0, 155.5, "hiit", 6, "active", "perf", Targets(2393, 4280, 4500, 249, 572, 135)),
        Case("m", 15.0, 183.0, 109.5, "mixed", 4, "desk", "maintain", Targets(2169, 3080, 3080, 175, 388, 92)),
        Case("f", 14.0, 156.0, 81.5, "endurance", 2, "desk", "maintain", Targets(1559, 2100, 2100, 130, 280, 51)),
        Case("m", 66.0, 154.5, 143.0, "hiit", 2, "feet", "maintain", Targets(2071, 2960, 2960, 229, 311, 89)),
        Case("f", 64.0, 152.0, 115.0, "mixed", 7, "feet", "gain", Targets(1619, 2730, 3000, 207, 341, 90)),
        Case("m", 22.0, 196.5, 157.0, "mixed", 6, "feet", "perf", Targets(2693, 4390, 4610, 251, 591, 138)),
        Case("f", 37.0, 183.0, 51.5, "endurance", 6, "feet", "lose", Targets(1313, 2300, 1840, 113, 246, 45)),
        Case("m", 54.0, 198.0, 48.5, "mixed", 6, "feet", "perf", Targets(1458, 2380, 2490, 78, 376, 75)),
        Case("f", 26.0, 157.0, 124.5, "endurance", 1, "feet", "perf", Targets(1935, 2660, 2790, 174, 355, 75)),
        Case("m", 71.0, 145.0, 76.0, "cardio", 5, "active", "perf", Targets(1316, 2240, 2350, 122, 306, 71)),
        Case("f", 45.0, 171.5, 57.0, "endurance", 3, "active", "maintain", Targets(1256, 2040, 2040, 91, 307, 50)),
        Case("m", 64.0, 182.5, 38.5, "hiit", 4, "desk", "maintain", Targets(1211, 1770, 1770, 62, 261, 53)),
        Case("f", 44.0, 163.5, 61.0, "mixed", 4, "feet", "perf", Targets(1251, 1900, 2000, 98, 267, 60)),
        Case("m", 15.0, 204.5, 116.0, "cardio", 1, "desk", "lose", Targets(2368, 2980, 2390, 255, 181, 72)),
        Case("f", 41.0, 168.0, 38.5, "mixed", 4, "feet", "gain", Targets(1069, 1620, 1790, 69, 257, 54)),
        Case("m", 47.0, 182.0, 72.0, "strength", 7, "active", "gain", Targets(1628, 2790, 3070, 130, 431, 92)),
        Case("f", 37.0, 168.0, 117.5, "strength", 2, "feet", "lose", Targets(1879, 2610, 2090, 259, 104, 71)),
        Case("m", 26.0, 194.0, 72.0, "endurance", 4, "active", "gain", Targets(1808, 3070, 3380, 130, 528, 83)),
        Case("f", 26.0, 171.0, 82.5, "cardio", 4, "feet", "gain", Targets(1603, 2470, 2720, 149, 347, 82)),
        Case("m", 24.0, 160.5, 119.5, "hiit", 7, "desk", "lose", Targets(2083, 3450, 2760, 263, 240, 83)),
        Case("f", 49.0, 178.5, 76.0, "strength", 4, "feet", "maintain", Targets(1470, 2180, 2180, 122, 277, 65)),
        Case("m", 47.0, 156.0, 151.5, "hiit", 5, "active", "maintain", Targets(2260, 3900, 3900, 242, 470, 117)),
        Case("f", 27.0, 159.0, 97.5, "endurance", 7, "active", "perf", Targets(1673, 3220, 3380, 137, 521, 83)),
        Case("m", 41.0, 181.0, 89.0, "mixed", 1, "feet", "lose", Targets(1821, 2470, 1970, 196, 164, 59)),
        Case("f", 59.0, 176.0, 140.0, "endurance", 1, "desk", "maintain", Targets(2044, 2610, 2610, 224, 240, 84)),
        Case("m", 33.0, 204.0, 89.5, "endurance", 2, "active", "lose", Targets(2010, 3120, 2490, 197, 288, 61)),
        Case("f", 39.0, 149.0, 152.5, "hiit", 4, "feet", "perf", Targets(2100, 3280, 3440, 244, 384, 103)),
        Case("m", 38.0, 209.5, 134.0, "strength", 5, "active", "lose", Targets(2464, 4000, 3250, 295, 297, 98)),
        Case("f", 28.0, 205.0, 55.0, "mixed", 7, "active", "maintain", Targets(1530, 2730, 2730, 88, 410, 82)),
        Case("m", 39.0, 178.5, 87.0, "cardio", 4, "desk", "gain", Targets(1796, 2590, 2840, 157, 362, 85)),
        Case("f", 38.0, 176.0, 157.5, "mixed", 6, "active", "gain", Targets(2324, 4020, 4420, 284, 522, 133)),
        Case("m", 75.0, 201.5, 90.5, "cardio", 2, "desk", "gain", Targets(1794, 2370, 2610, 163, 314, 78)),
        Case("f", 34.0, 157.5, 47.0, "endurance", 3, "desk", "lose", Targets(1123, 1600, 1280, 103, 147, 31)),
        Case("m", 58.0, 146.5, 75.0, "strength", 1, "feet", "gain", Targets(1381, 1860, 2040, 135, 238, 61)),
        Case("f", 68.0, 175.0, 130.5, "endurance", 7, "active", "lose", Targets(1898, 3650, 2920, 287, 268, 78)),
        Case("m", 78.0, 188.0, 116.0, "endurance", 3, "active", "maintain", Targets(1950, 3170, 3170, 186, 433, 77)),
        Case("f", 52.0, 196.0, 128.5, "endurance", 4, "desk", "maintain", Targets(2089, 3130, 3130, 206, 403, 77)),
        Case("m", 41.0, 171.5, 81.5, "mixed", 2, "active", "maintain", Targets(1687, 2550, 2550, 130, 334, 77)),
        Case("f", 50.0, 182.5, 39.0, "hiit", 1, "feet", "perf", Targets(1120, 1530, 1600, 62, 230, 48)),
        Case("m", 26.0, 198.0, 87.0, "mixed", 6, "feet", "maintain", Targets(1983, 3230, 3230, 139, 450, 97)),
        Case("f", 52.0, 144.0, 99.0, "cardio", 6, "feet", "maintain", Targets(1469, 2440, 2440, 158, 288, 73)),
        Case("m", 39.0, 163.0, 124.5, "hiit", 3, "feet", "perf", Targets(2074, 3100, 3260, 199, 396, 98)),
        Case("f", 21.0, 156.5, 39.5, "endurance", 4, "feet", "maintain", Targets(1107, 1770, 1770, 63, 283, 43)),
        Case("m", 30.0, 195.5, 47.5, "strength", 3, "desk", "maintain", Targets(1552, 2070, 2070, 76, 302, 62)),
        Case("f", 51.0, 166.0, 102.0, "strength", 2, "desk", "maintain", Targets(1642, 2120, 2120, 163, 223, 64)),
        Case("m", 45.0, 199.0, 107.0, "strength", 5, "desk", "perf", Targets(2094, 2980, 3130, 171, 400, 94)),
        Case("f", 36.0, 164.0, 152.5, "endurance", 5, "desk", "perf", Targets(2209, 3480, 3650, 214, 492, 92)),
        Case("m", 63.0, 194.0, 88.0, "hiit", 3, "active", "gain", Targets(1783, 2840, 3130, 158, 413, 94)),
        Case("f", 17.0, 174.0, 89.0, "cardio", 4, "desk", "gain", Targets(1732, 2490, 2740, 160, 341, 82)),
        Case("m", 29.0, 145.0, 95.5, "hiit", 7, "feet", "lose", Targets(1721, 3020, 2420, 210, 231, 73)),
        Case("f", 40.0, 169.5, 97.0, "cardio", 2, "desk", "lose", Targets(1668, 2200, 1760, 213, 97, 58)),
        Case("m", 56.0, 151.0, 85.0, "strength", 6, "desk", "gain", Targets(1519, 2230, 2460, 153, 296, 74)),
        Case("f", 21.0, 141.5, 80.0, "cardio", 7, "active", "lose", Targets(1418, 2580, 2070, 176, 202, 62)),
        Case("m", 60.0, 152.0, 122.0, "cardio", 3, "desk", "perf", Targets(1875, 2590, 2720, 195, 301, 82)),
        Case("f", 36.0, 185.0, 58.0, "endurance", 2, "feet", "perf", Targets(1395, 2020, 2120, 81, 332, 52)),
        Case("m", 21.0, 148.5, 112.5, "cardio", 2, "desk", "perf", Targets(1953, 2580, 2710, 180, 315, 81)),
        Case("f", 16.0, 189.0, 133.0, "mixed", 1, "desk", "maintain", Targets(2270, 2850, 2850, 213, 306, 86)),
        Case("m", 21.0, 163.0, 104.0, "cardio", 5, "feet", "maintain", Targets(1959, 3130, 3130, 166, 405, 94)),
        Case("f", 59.0, 144.5, 39.5, "endurance", 3, "desk", "maintain", Targets(842, 1200, 1200, 63, 172, 29)),
        Case("m", 30.0, 150.0, 149.0, "strength", 5, "desk", "maintain", Targets(2283, 3250, 3250, 238, 354, 98)),
        Case("f", 15.0, 177.0, 107.0, "strength", 5, "feet", "maintain", Targets(1940, 2960, 2960, 171, 369, 89)),
        Case("m", 76.0, 190.0, 112.5, "endurance", 7, "desk", "gain", Targets(1938, 3340, 3680, 203, 515, 90)),
        Case("f", 33.0, 204.0, 132.0, "strength", 6, "desk", "lose", Targets(2269, 3340, 2670, 290, 198, 80)),
        Case("m", 46.0, 147.5, 138.5, "strength", 3, "desk", "gain", Targets(2082, 2780, 3060, 249, 309, 92)),
        Case("f", 62.0, 204.0, 139.0, "hiit", 3, "active", "lose", Targets(2194, 3500, 2800, 306, 205, 84)),
        Case("m", 73.0, 207.5, 156.5, "hiit", 1, "feet", "gain", Targets(2502, 3420, 3760, 282, 404, 113)),
        Case("f", 14.0, 147.5, 118.5, "cardio", 5, "feet", "perf", Targets(1876, 3000, 3150, 190, 384, 95)),
        Case("m", 59.0, 197.0, 99.0, "strength", 6, "active", "maintain", Targets(1931, 3230, 3230, 158, 431, 97)),
        Case("f", 28.0, 175.0, 152.0, "mixed", 5, "active", "lose", Targets(2313, 3870, 3120, 334, 235, 94)),
        Case("m", 15.0, 143.0, 58.0, "strength", 6, "feet", "gain", Targets(1404, 2200, 2420, 104, 337, 73)),
        Case("f", 35.0, 143.0, 152.0, "endurance", 3, "feet", "maintain", Targets(2078, 3170, 3170, 243, 345, 91)),
        Case("m", 42.0, 193.0, 98.0, "cardio", 4, "desk", "gain", Targets(1981, 2850, 3140, 176, 398, 94)),
        Case("f", 35.0, 203.5, 153.0, "cardio", 2, "feet", "lose", Targets(2466, 3500, 2800, 337, 156, 92)),
        Case("m", 74.0, 147.5, 111.5, "hiit", 2, "desk", "gain", Targets(1672, 2220, 2450, 201, 245, 74)),
        Case("f", 14.0, 203.5, 46.0, "cardio", 7, "active", "lose", Targets(1501, 2730, 2190, 101, 298, 66)),
        Case("m", 45.0, 194.5, 149.0, "mixed", 1, "feet", "lose", Targets(2486, 3370, 2690, 328, 144, 89)),
        Case("f", 22.0, 198.0, 56.0, "mixed", 2, "desk", "perf", Targets(1527, 2000, 2100, 90, 293, 63)),
        Case("m", 37.0, 177.0, 149.5, "endurance", 3, "active", "lose", Targets(2421, 3930, 3180, 329, 264, 90)),
        Case("f", 57.0, 154.5, 104.5, "mixed", 6, "desk", "maintain", Targets(1565, 2390, 2390, 167, 269, 72)),
        Case("m", 52.0, 190.5, 110.0, "strength", 6, "desk", "lose", Targets(2036, 2990, 2390, 242, 194, 72)),
        Case("f", 15.0, 194.0, 82.0, "cardio", 2, "feet", "maintain", Targets(1797, 2550, 2550, 131, 333, 77)),
        Case("m", 72.0, 157.0, 121.0, "hiit", 5, "desk", "gain", Targets(1836, 2800, 3080, 218, 345, 92)),
        Case("f", 34.0, 178.5, 108.5, "strength", 6, "desk", "maintain", Targets(1870, 2750, 2750, 174, 327, 83)),
        Case("m", 31.0, 199.0, 46.0, "hiit", 1, "feet", "perf", Targets(1554, 2120, 2230, 74, 333, 67)),
        Case("f", 29.0, 161.5, 97.0, "cardio", 2, "active", "perf", Targets(1673, 2540, 2670, 155, 333, 80)),
        Case("m", 72.0, 148.0, 38.0, "mixed", 5, "desk", "maintain", Targets(950, 1400, 1500, 61, 213, 45)),
        Case("f", 61.0, 156.0, 46.5, "mixed", 5, "feet", "gain", Targets(974, 1530, 1690, 84, 224, 51)),
        Case("m", 37.0, 193.0, 117.0, "strength", 2, "feet", "gain", Targets(2196, 3050, 3360, 211, 402, 101)),
        Case("f", 47.0, 167.0, 152.0, "hiit", 1, "feet", "gain", Targets(2168, 2960, 3250, 274, 318, 98)),
        Case("m", 30.0, 143.0, 116.0, "strength", 2, "desk", "lose", Targets(1909, 2460, 1970, 255, 80, 70)),
        Case("f", 28.0, 192.0, 59.5, "endurance", 6, "feet", "maintain", Targets(1494, 2610, 2610, 95, 414, 64)),
        Case("m", 64.0, 199.5, 149.0, "mixed", 1, "active", "perf", Targets(2422, 3520, 3700, 238, 437, 111)),
        Case("f", 17.0, 201.0, 50.0, "endurance", 7, "feet", "gain", Targets(1510, 2760, 3030, 90, 501, 74)),
        Case("m", 61.0, 175.0, 120.0, "cardio", 4, "desk", "gain", Targets(1994, 2870, 3160, 216, 360, 95)),
        Case("f", 57.0, 182.5, 142.0, "endurance", 6, "desk", "maintain", Targets(2115, 3490, 3490, 227, 454, 85)),
        Case("m", 51.0, 168.5, 114.5, "mixed", 6, "active", "maintain", Targets(1948, 3370, 3370, 183, 432, 101)),
        Case("f", 39.0, 202.0, 146.0, "hiit", 1, "feet", "maintain", Targets(2367, 3230, 3230, 234, 355, 97)),
        Case("m", 60.0, 152.5, 90.0, "endurance", 3, "desk", "perf", Targets(1558, 2220, 2330, 126, 328, 57)),
        Case("f", 35.0, 190.0, 80.0, "mixed", 6, "active", "maintain", Targets(1652, 2860, 2860, 128, 394, 86)),
        Case("m", 34.0, 190.5, 88.0, "mixed", 4, "desk", "lose", Targets(1906, 2710, 2160, 194, 200, 65)),
        Case("f", 77.0, 141.0, 131.5, "hiit", 1, "active", "perf", Targets(1650, 2420, 2540, 210, 247, 79)),
        Case("m", 15.0, 157.0, 106.0, "endurance", 5, "desk", "gain", Targets(1971, 3100, 3420, 191, 475, 84)),
        Case("f", 62.0, 147.5, 46.0, "hiit", 7, "desk", "maintain", Targets(911, 1510, 1510, 74, 202, 45)),
        Case("m", 69.0, 153.0, 111.0, "strength", 1, "feet", "perf", Targets(1726, 2320, 2440, 178, 268, 73)),
        Case("f", 27.0, 153.0, 141.0, "strength", 1, "active", "gain", Targets(2070, 2990, 3290, 254, 346, 99)),
        Case("m", 57.0, 145.0, 145.5, "cardio", 2, "feet", "gain", Targets(2081, 2960, 3250, 262, 330, 98)),
        Case("f", 41.0, 150.5, 126.5, "strength", 6, "desk", "gain", Targets(1840, 2700, 2970, 228, 314, 89)),
        Case("m", 38.0, 168.0, 145.5, "hiit", 4, "feet", "lose", Targets(2320, 3620, 2900, 320, 209, 87)),
        Case("f", 52.0, 202.0, 120.5, "strength", 3, "desk", "perf", Targets(2047, 2730, 2870, 193, 331, 86)),
        Case("m", 30.0, 168.0, 150.0, "endurance", 3, "active", "lose", Targets(2405, 3910, 3160, 330, 258, 90)),
        Case("f", 14.0, 157.0, 70.0, "cardio", 1, "desk", "gain", Targets(1450, 1830, 2010, 126, 242, 60)),
        Case("m", 48.0, 164.5, 108.5, "cardio", 4, "feet", "perf", Targets(1878, 2890, 3040, 174, 381, 91)),
        Case("f", 39.0, 171.0, 141.5, "endurance", 5, "desk", "perf", Targets(2128, 3350, 3520, 198, 489, 86)),
        Case("m", 71.0, 158.5, 106.0, "strength", 7, "desk", "lose", Targets(1701, 2580, 2060, 233, 138, 64)),
        Case("f", 15.0, 209.0, 81.0, "hiit", 4, "active", "perf", Targets(1880, 3120, 3280, 130, 470, 98)),
        Case("m", 35.0, 201.5, 57.0, "mixed", 7, "desk", "maintain", Targets(1659, 2630, 2630, 91, 389, 79)),
        Case("f", 77.0, 163.5, 116.0, "strength", 2, "feet", "lose", Targets(1636, 2270, 1820, 255, 43, 70)),
        Case("m", 52.0, 141.0, 67.5, "cardio", 5, "feet", "gain", Targets(1301, 2080, 2290, 122, 295, 69)),
        Case("f", 65.0, 205.0, 50.5, "cardio", 4, "active", "maintain", Targets(1300, 2130, 2130, 81, 308, 64)),
        Case("m", 63.0, 157.0, 79.0, "mixed", 6, "feet", "lose", Targets(1461, 2380, 1910, 174, 175, 57)),
        Case("f", 21.0, 157.0, 151.0, "hiit", 7, "active", "maintain", Targets(2225, 4130, 4130, 242, 512, 124)),
        Case("m", 76.0, 144.0, 72.5, "strength", 1, "feet", "perf", Targets(1250, 1680, 1770, 116, 207, 53)),
        Case("f", 75.0, 149.5, 149.5, "mixed", 6, "desk", "maintain", Targets(1893, 2900, 2900, 239, 284, 90)),
        Case("m", 54.0, 153.0, 157.0, "mixed", 3, "active", "perf", Targets(2261, 3540, 3720, 251, 427, 112)),
        Case("f", 45.0, 152.0, 109.0, "cardio", 7, "desk", "gain", Targets(1654, 2680, 2950, 196, 341, 89)),
        Case("m", 48.0, 177.0, 117.5, "cardio", 3, "feet", "maintain", Targets(2046, 3030, 3030, 188, 365, 91)),
        Case("f", 27.0, 193.0, 43.0, "endurance", 1, "desk", "lose", Targets(1340, 1710, 1370, 95, 173, 33)),
        Case("m", 38.0, 168.0, 55.5, "hiit", 2, "desk", "maintain", Targets(1420, 1890, 1890, 89, 255, 57)),
        Case("f", 23.0, 141.0, 74.0, "hiit", 3, "desk", "lose", Targets(1345, 1880, 1500, 163, 111, 45)),
        Case("m", 21.0, 154.0, 48.0, "mixed", 3, "desk", "perf", Targets(1343, 1830, 1920, 77, 273, 58)),
        Case("f", 65.0, 177.0, 110.0, "strength", 4, "active", "perf", Targets(1720, 2720, 2850, 176, 343, 86)),
        Case("m", 16.0, 190.5, 53.5, "cardio", 7, "desk", "perf", Targets(1651, 2670, 2810, 86, 428, 84)),
        Case("f", 24.0, 184.0, 133.0, "cardio", 4, "active", "perf", Targets(2199, 3610, 3790, 213, 478, 114)),
        Case("m", 23.0, 173.0, 110.0, "hiit", 6, "feet", "lose", Targets(2071, 3500, 2800, 242, 269, 84)),
        Case("f", 35.0, 196.0, 64.0, "strength", 5, "feet", "lose", Targets(1529, 2330, 1870, 141, 201, 56)),
        Case("m", 73.0, 182.0, 50.5, "hiit", 7, "feet", "maintain", Targets(1283, 2250, 2250, 81, 329, 68)),
        Case("f", 42.0, 187.0, 101.0, "cardio", 3, "active", "maintain", Targets(1808, 2860, 2860, 162, 360, 86)),
        Case("m", 67.0, 204.0, 96.0, "endurance", 4, "feet", "maintain", Targets(1905, 3050, 3050, 154, 440, 75)),
        Case("f", 52.0, 145.0, 83.0, "strength", 7, "active", "gain", Targets(1315, 2260, 2480, 149, 305, 74)),
        Case("m", 22.0, 175.0, 71.0, "cardio", 2, "active", "lose", Targets(1699, 2580, 2070, 156, 222, 62)),
        Case("f", 45.0, 158.0, 56.0, "endurance", 6, "active", "maintain", Targets(1162, 2150, 2150, 90, 328, 53)),
        Case("m", 22.0, 142.0, 127.5, "hiit", 4, "feet", "gain", Targets(2058, 3210, 3530, 230, 414, 106)),
        Case("f", 30.0, 201.0, 112.5, "mixed", 4, "active", "lose", Targets(2070, 3350, 2680, 248, 242, 80)),
        Case("m", 59.0, 165.0, 130.5, "mixed", 7, "active", "perf", Targets(2046, 3650, 3840, 209, 492, 115)),
        Case("f", 73.0, 154.0, 65.0, "mixed", 1, "desk", "perf", Targets(1087, 1360, 1430, 104, 157, 43)),
        Case("m", 28.0, 180.0, 106.0, "endurance", 5, "active", "gain", Targets(2050, 3640, 4000, 191, 589, 98)),
        Case("f", 19.0, 176.0, 68.0, "cardio", 3, "feet", "perf", Targets(1524, 2260, 2370, 109, 324, 71)),
        Case("m", 46.0, 166.5, 109.5, "hiit", 3, "active", "gain", Targets(1911, 3050, 3350, 197, 413, 101)),
        Case("f", 36.0, 192.5, 82.0, "endurance", 4, "desk", "perf", Targets(1682, 2520, 2650, 115, 401, 65)),
        Case("m", 59.0, 168.0, 89.0, "mixed", 3, "feet", "gain", Targets(1650, 2420, 2660, 160, 325, 80)),
        Case("f", 31.0, 154.5, 117.0, "strength", 2, "feet", "lose", Targets(1820, 2530, 2020, 257, 91, 70)),
        Case("m", 78.0, 207.0, 88.0, "hiit", 7, "active", "lose", Targets(1789, 3320, 2650, 194, 289, 80)),
        Case("f", 48.0, 166.0, 131.0, "mixed", 7, "active", "maintain", Targets(1947, 3470, 3470, 210, 424, 104)),
        Case("m", 69.0, 142.0, 90.5, "hiit", 2, "feet", "maintain", Targets(1453, 2080, 2080, 145, 236, 62)),
        Case("f", 43.0, 147.0, 83.0, "strength", 7, "feet", "perf", Targets(1373, 2220, 2330, 133, 292, 70)),
        Case("m", 47.0, 159.5, 134.0, "cardio", 6, "desk", "gain", Targets(2107, 3290, 3620, 241, 419, 109)),
        Case("f", 43.0, 183.0, 94.0, "mixed", 6, "feet", "perf", Targets(1708, 2780, 2920, 150, 382, 88)),
        Case("m", 56.0, 190.0, 87.0, "endurance", 7, "active", "gain", Targets(1783, 3430, 3770, 157, 579, 92)),
        Case("f", 24.0, 204.0, 63.0, "cardio", 5, "desk", "perf", Targets(1624, 2440, 2560, 101, 366, 77)),
        Case("m", 27.0, 203.0, 100.0, "cardio", 4, "active", "gain", Targets(2139, 3510, 3860, 180, 524, 116)),
        Case("f", 59.0, 176.0, 148.0, "endurance", 3, "desk", "perf", Targets(2124, 3030, 3180, 207, 388, 89)),
        Case("m", 17.0, 187.0, 97.5, "mixed", 4, "active", "lose", Targets(2064, 3340, 2670, 215, 273, 80)),
        Case("f", 52.0, 168.0, 86.0, "hiit", 4, "active", "perf", Targets(1489, 2470, 2600, 138, 337, 78)),
        Case("f", 80.0, 140.0, 38.0, "strength", 1, "desk", "lose", Targets(694, 860, 1200, 84, 135, 36)),
        Case("m", 79.0, 145.0, 40.0, "strength", 1, "desk", "lose", Targets(916, 1140, 1500, 88, 186, 45)),
        Case("m", 20.0, 200.0, 150.0, "endurance", 7, "active", "perf", Targets(2655, 5110, 5370, 210, 838, 131)),
        Case("f", 25.0, 170.0, 60.0, "endurance", 7, "active", "gain", Targets(1377, 2650, 2910, 108, 460, 71)),
        )
    }
}
