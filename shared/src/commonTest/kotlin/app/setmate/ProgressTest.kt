package app.setmate

import app.setmate.ui.DarkPalette
import app.setmate.ui.LightPalette
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Weights in workouts, progress from workout to workout, foods and plate colours. */
class ProgressTest {
    @Test
    fun exerciseLinesWithAndWithoutWeights() {
        assertEquals(Lift("Bench press", 4, "8", 80.0), parseLift("Bench press 4×8 · 80 kg"))
        assertEquals(Lift("Bench press", 4, "8", 82.5), parseLift("Bench press 4x8 @ 82,5kg"))
        assertEquals(Lift("Squat", 5, "5", 0.0), parseLift("Squat 5x5"))
        assertEquals(Lift("Plank", 3, "45s", 0.0), parseLift("Plank 3×45s"))
        assertEquals(Lift("Deadlift", 0, "", 140.0), parseLift("Deadlift · 140 kg"))
        assertEquals(Lift("Pull-up", 0, "", 0.0), parseLift("Pull-up"))
        assertEquals(Lift("Box jump", 3, "10", 0.0), parseLift("Box jump 3x10"))
        // text that doesn't follow the pattern stays whole
        assertEquals("Bench press 4×8 heavy", parseLift("Bench press 4×8 heavy").name)
        assertEquals("21s", parseLift("21s").name)

        assertEquals("Bench press 4×8 · 80 kg", exerciseLine("Bench press", "4", "8", "80"))
        assertEquals("Bench press 4×8 · 82.5 kg", exerciseLine("Bench press", "4", "8", "82,5"))
        assertEquals("Bench press 4×8", exerciseLine("Bench press", "4", "8", ""))
        assertEquals("Bench press · 80 kg", exerciseLine("Bench press", "", "8", "80"))
        assertEquals("Plank 3×45s", exerciseLine("Plank", "3", " 45 s", "0"))
        // what's written is read back the same
        for (l in listOf("Bench press 4×8 · 80 kg", "Plank 3×45s", "Deadlift · 140 kg", "Lunge")) assertEquals(l, parseLift(l).line)

        assertEquals("Bench press" to "4×8 · 80 kg", exerciseParts("Bench press 4×8 · 80 kg"))
        assertEquals("Bench press", cleanExercise("Bench press 4×8 · 80 kg"))
        assertEquals(20, workoutMinutes(listOf("Bench press 4×8 · 80 kg", "Row 4×10 · 60 kg")))
    }

    @Test
    fun changesFromLastTime() {
        assertEquals(Change("+2.5 kg", 1), compareLifts(parseLift("Bench 4×8 · 82.5 kg"), parseLift("Bench 4×8 · 80 kg")))
        assertEquals(Change("−5 kg", -1), compareLifts(parseLift("Bench 4×8 · 75 kg"), parseLift("Bench 4×8 · 80 kg")))
        assertEquals(Change("+2 reps", 1), compareLifts(parseLift("Bench 4×10 · 80 kg"), parseLift("Bench 4×8 · 80 kg")))
        assertEquals(Change("−1 rep", -1), compareLifts(parseLift("Pull-up 3×9"), parseLift("Pull-up 3×10")))
        assertEquals(Change("+15 s", 1), compareLifts(parseLift("Plank 3×60s"), parseLift("Plank 3×45s")))
        assertEquals(Change("+1 set", 1), compareLifts(parseLift("Bench 5×8 · 80 kg"), parseLift("Bench 4×8 · 80 kg")))
        assertEquals(Change("Same as last time", 0), compareLifts(parseLift("Bench 4×8 · 80 kg"), parseLift("bench 4x8 @ 80kg")))
        assertEquals(Change("Now with 10 kg", 1), compareLifts(parseLift("Lunge 3×10 · 10 kg"), parseLift("Lunge 3×10")))
    }

    private val history = listOf(
        Logged("a", "Push day", 1_000, listOf("Bench press 4×8 · 60 kg", "Plank 3×45s"), private = false),
        Logged("b", "Push day", 2_000, listOf("Bench press 4×8 · 62.5 kg", "Bench press 2×5 · 70 kg", "Overhead press 3×8"), private = true),
        Logged("c", "Legs", 3_000, listOf("Squat 5×5 · 100 kg"), private = true),
        Logged("d", "Push day", 4_000, listOf("bench  press 4×8 · 67.5 kg", "Plank 3×60s", "Pull-up 3×8"), private = false),
    )

    @Test
    fun eachWorkoutComparedWithTheLastTimeOfEachExercise() {
        val d = changesFor(history[3], history)
        // the heaviest bench of workout b (70 kg) is what d is compared with
        assertEquals(Change("−2.5 kg", -1), d.getValue("bench press").first)
        assertEquals("b", d.getValue("bench press").second.workoutId)
        assertEquals(Change("+15 s", 1), d.getValue("plank").first)
        assertEquals("a", d.getValue("plank").second.workoutId)
        // first time: no comparison
        assertNull(d["pull-up"])
        assertTrue(changesFor(history[0], history).isEmpty())
    }

    @Test
    fun progressLinesPerExercise() {
        val p = progressOf(history)
        // most recently trained first
        assertEquals(listOf("Bench press", "Plank", "Pull-up", "Squat", "Overhead press"), p.map { it.name })
        val bench = p.first()
        assertEquals(Measure.Kg, bench.measure)
        assertEquals(listOf(60.0, 70.0, 67.5), bench.sessions.map { bench.value(it) })
        assertEquals(7.5, bench.total)
        assertEquals(Change("−2.5 kg", -1), bench.change)
        val plank = p.first { it.name == "Plank" }
        assertEquals(Measure.Seconds, plank.measure)
        assertEquals(15.0, plank.total)
        val pull = p.first { it.name == "Pull-up" }
        assertEquals(Measure.Reps, pull.measure)
        assertNull(pull.change)
        // an exercise with nothing to measure has no line
        assertTrue(progressOf(listOf(Logged("x", "Stretch", 1, listOf("Stretching"), false))).isEmpty())
        // a log without the measure is left out of the line instead of dropping it to 0
        val mixed = progressOf(listOf(Logged("1", "A", 1, listOf("Row 3×10 · 50 kg"), false), Logged("2", "B", 2, listOf("Row 3×10"), false)))
        assertEquals(listOf(50.0), mixed.single().sessions.map { mixed.single().value(it) })
    }

    @Test
    fun lastTimeFillsInANewWorkout() {
        assertEquals(Lift("bench  press", 4, "8", 67.5), lastLift("Bench press", history))
        assertEquals(Lift("Squat", 5, "5", 100.0), lastLift("squat", history))
        assertNull(lastLift("Deadlift", history))
    }

    @Test
    fun foodsAreFoundWithOrWithoutAccents() {
        assertEquals("Polenta (mămăligă)", searchFoods("mamaliga").single().n)
        assertEquals("Cașcaval cheese", searchFoods("cascaval").single().n)
        assertTrue(searchFoods("chicken").first().n.startsWith("Chicken"))
        assertEquals(FOODS.size, searchFoods("  ").size)
        assertEquals(FOODS.size, FOODS.map { it.n }.toSet().size)
        assertTrue(FOODS.all { it.cat.isNotEmpty() && it.kcal >= 0 && (it.pc == null) == (it.pn == null) })
        // foods from earlier versions keep their names (Recent finds them by name)
        for (n in listOf("Chicken breast (cooked)", "Eggs", "Oats", "Banana", "Whey protein", "Beer")) assertTrue(FOODS.any { it.n == n }, n)
    }

    @Test
    fun platesStepFromVioletToGreen() {
        for (pal in listOf(LightPalette, DarkPalette)) {
            assertEquals(listOf(pal.plateSteps.first()), pal.plates(1))
            assertEquals(listOf(pal.plateSteps.first(), pal.plateSteps.last()), pal.plates(2))
            assertEquals(listOf(0, 2, 4, 6).map { pal.plateSteps[it] }, pal.plates(4))
            assertEquals(pal.plateSteps, pal.plates(7))
            for (n in 1..7) assertEquals(n, pal.plates(n).size)
        }
    }
}
