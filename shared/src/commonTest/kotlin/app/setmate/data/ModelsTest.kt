package app.setmate.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Reading what is stored in Firestore. Accounts made with the previous web app
 * saved some numbers as text, left fields out and kept names of sample people,
 * so every reader has to accept those documents and give sensible values.
 */
class ModelsTest {
    @Test
    fun numbersSavedAsTextStillRead() {
        val me = Me.from(
            mapOf(
                "name" to "Robert", "yrs" to 2L, "mo" to "6", "min" to "4",
                "m" to mapOf("weight" to "86,5", "height" to 183L, "chest" to 104.0, "waist" to ""),
            ),
        )
        assertEquals("2", me.yrs)
        assertEquals("6", me.mo)
        assertEquals(4, me.min)
        // empty measurements are left out; whole numbers lose their ".0"
        assertEquals(mapOf("weight" to "86,5", "height" to "183", "chest" to "104"), me.m)
    }

    @Test
    fun missingFieldsGetTheDefaults() {
        val me = Me.from(emptyMap())
        assertEquals(Me(), me)
        assertEquals(3, me.min)
        assertEquals(Cal(sex = "", age = "", type = "strength", days = 3, life = "desk", goal = "maintain"), me.cal)
    }

    @Test
    fun outOfRangeSettingsAreClamped() {
        assertEquals(1, Me.from(mapOf("min" to 0L)).min)
        assertEquals(7, Me.from(mapOf("min" to 12L)).min)
        assertEquals(7, Cal.from(mapOf("days" to 9L)).days)
        assertEquals(0, Cal.from(mapOf("days" to -1L)).days)
        assertEquals(0, Cal.from(mapOf("days" to 0L)).days)
        assertEquals(3, Cal.from(emptyMap()).days)
    }

    @Test
    fun followsKeepOnlyRealUsernames() {
        val me = Me.from(mapOf("fol" to listOf("maya_lifts", "Sample Person", "ab", "x".repeat(25), "dan.k", 42L)))
        assertEquals(listOf("maya_lifts", "dan.k"), me.fol)
    }

    @Test
    fun recordsSurviveARoundTrip() {
        val r = Record("Bench press", 100.0, 5, 0, "2026-12-01", Prev(97.5, 5, 0, "2026-11-01"))
        val stored = r.toMap()
        // whole numbers are stored as whole numbers, like the web app did
        assertEquals(100L, stored["kg"])
        assertEquals(97.5, (stored["prev"] as Map<*, *>)["kg"])
        @Suppress("UNCHECKED_CAST")
        assertEquals(r, Record.from(stored as Map<String, Any?>))
        assertEquals(Record("Plank", 0.0, 0, 90, "", null), Record.from(mapOf("ex" to "Plank", "sec" to "90")))
    }

    @Test
    fun recordsWithoutAnExerciseAreSkipped() {
        assertNull(Record.from(mapOf("kg" to 100L)))
        assertNull(Record.from(mapOf("ex" to "   ", "kg" to 100L)))
        val me = Me.from(mapOf("pr" to listOf(mapOf("ex" to "Squat", "kg" to 140L), mapOf("kg" to 1L), "not a record")))
        assertEquals(listOf("Squat"), me.pr.map { it.ex })
    }

    @Test
    fun foodEntriesSurviveARoundTrip() {
        val e = FoodEntry("f1", "2026-12-05", "lunch", "Chicken breast (cooked)", 150.0, "g", 247.5, 46.5, 0.0, 5.4, 1_765_000_000_000)
        @Suppress("UNCHECKED_CAST")
        assertEquals(e, FoodEntry.from("f1", e.toMap() as Map<String, Any?>))
        assertEquals(150L, e.toMap()["qty"])
        assertEquals(247.5, e.toMap()["kcal"])
        assertEquals("150 g", e.qtyText)
        assertEquals("2 × egg", e.copy(qty = 2.0, unit = "egg").qtyText)
        assertEquals("250 ml", e.copy(qty = 250.0, unit = "ml").qtyText)
    }

    @Test
    fun foodTotalsAddUp() {
        val a = FoodEntry("a", "d", "breakfast", "Oats", 80.0, "g", 300.0, 10.0, 54.0, 5.0, 0)
        val b = FoodEntry("b", "d", "breakfast", "Milk", 200.0, "ml", 128.0, 6.6, 9.6, 7.0, 0)
        assertEquals(Totals(428.0, 16.6, 63.6, 12.0), listOf(a, b).totals())
        assertEquals(Totals(), emptyList<FoodEntry>().totals())
    }

    @Test
    fun checkinsAreReadSafely() {
        assertEquals(10, Checkin.from("2026-12-05", mapOf("grade" to 15L)).grade)
        assertEquals(0, Checkin.from("2026-12-05", mapOf("grade" to -3L)).grade)
        assertEquals(8, Checkin.from("2026-12-05", mapOf("grade" to "8")).grade)
        // only a real true shares a check-in with buddies
        assertTrue(Checkin.from("d", mapOf("sh" to true)).sh)
        assertFalse(Checkin.from("d", mapOf("sh" to "true")).sh)
        assertFalse(Checkin.from("d", emptyMap()).sh)
        val ck = Checkin("2026-12-05", "data:image/jpeg;base64,xyz", "Legs", 8, true)
        assertEquals(ck, Checkin.from(ck.day, ck.toMap()))
    }

    @Test
    fun postsFromOlderDocuments() {
        val p = Post.from(
            "p1",
            mapOf(
                "uid" to "u1", "author" to mapOf("n" to "  ", "u" to "Mihai_Power", "c" to "#1F9D8A"),
                "title" to "Leg day", "ex" to listOf("Squat 5x5", 3L, "Leg press 3x12"),
                "rx" to mapOf("u1" to listOf("🔥", "💪"), "u2" to listOf("🔥", 7L), "u3" to "not a list"),
                "cc" to -2L, "at" to 1_765_000_000_000.0,
            ),
        )
        // someone without a name shows as @username
        assertEquals("@Mihai_Power", p.author.n)
        assertEquals(listOf("Squat 5x5", "Leg press 3x12"), p.ex)
        assertEquals(2, p.count("🔥"))
        assertEquals(1, p.count("💪"))
        assertEquals(listOf("🔥", "💪"), p.mine("u1"))
        assertEquals(emptyList(), p.mine("u3"))
        assertEquals(0, p.cc)
        assertEquals(1_765_000_000_000, p.at)
        assertEquals("Setmate member", Post.from("p2", emptyMap()).author.n)
        assertEquals("Robert Ștefănescu", Post.from("p3", mapOf("author" to mapOf("n" to "Robert Ștefănescu", "u" to "rob"))).author.n)
    }

    @Test
    fun commentsAndRepliesAlwaysHaveAName() {
        assertEquals("Setmate member", Comment.from("c1", mapOf("n" to " ")).n)
        assertEquals("Ana", Comment.from("c1", mapOf("n" to "Ana")).n)
        // "sent workouts" are marked with k, saved as true or as 1 by older versions
        assertTrue(Comment.from("c1", mapOf("k" to true)).k)
        assertTrue(Comment.from("c1", mapOf("k" to 1L)).k)
        assertFalse(Comment.from("c1", mapOf("k" to "yes")).k)
        val r = Reply.from("r1", mapOf("n" to "", "t" to "Nice!", "photo" to "", "g" to 7L))
        assertEquals("Setmate member", r.n)
        assertNull(r.photo)
        assertEquals(7, r.g)
        assertEquals("data:x", Reply.from("r2", mapOf("photo" to "data:x")).photo)
    }

    @Test
    fun peopleAndRequestsShowAName() {
        assertEquals("Maya", Person.from("u1", mapOf("n" to "Maya", "u" to "maya_lifts")).name)
        assertEquals("@maya_lifts", Person.from("u1", mapOf("n" to " ", "u" to "maya_lifts")).name)
        assertEquals("Setmate member", Person.from("u1", emptyMap()).name)
        val q = BuddyRequest.from(mapOf("from" to "a", "to" to "b", "fromN" to "", "fromU" to "ana_lifts", "toN" to "Mihai", "toU" to "mihai", "at" to "5"))
        assertEquals("@ana_lifts", q.fromName)
        assertEquals("Mihai", q.toName)
        assertEquals(5L, q.at)
    }

    @Test
    fun storedValueHelpers() {
        assertEquals(80L, numberValue(80.0))
        assertEquals(80.5, numberValue(80.5))
        assertEquals(1e16, numberValue(1e16))
        val d = mapOf("a" to 80.0, "b" to 86.54, "c" to null, "d" to true, "e" to "x")
        assertEquals("80", d.text("a"))
        assertEquals("86.5", d.text("b"))
        assertEquals("", d.text("c"))
        assertEquals("", d.text("d"))
        assertEquals(0L, d.long("e"))
        assertEquals(emptyMap(), d.map("e"))
        assertEquals(emptyList(), d.strings("missing"))
    }
}
