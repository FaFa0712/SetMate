package app.setmate.data

import app.setmate.fmt1
import app.setmate.num

// What Setmate stores, read leniently: older versions saved some numbers as
// text ("80") and some fields may be missing.

internal fun Map<String, Any?>.text(k: String): String = when (val v = this[k]) {
    is String -> v
    is Number -> fmt1(v.toDouble())
    else -> ""
}

internal fun Map<String, Any?>.long(k: String): Long = num(this[k]).toLong()
internal fun Map<String, Any?>.int(k: String): Int = num(this[k]).toInt()
internal fun Map<String, Any?>.dbl(k: String): Double = num(this[k])
internal fun Map<String, Any?>.bool(k: String): Boolean = this[k] == true

@Suppress("UNCHECKED_CAST")
internal fun Map<String, Any?>.map(k: String): Map<String, Any?> = (this[k] as? Map<String, Any?>) ?: emptyMap()
internal fun Map<String, Any?>.strings(k: String): List<String> = (this[k] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()

@Suppress("UNCHECKED_CAST")
internal fun Map<String, Any?>.maps(k: String): List<Map<String, Any?>> = (this[k] as? List<*>)?.mapNotNull { it as? Map<String, Any?> } ?: emptyList()

/** A whole number is stored as a whole number (80, not 80.0), like the web app did. */
internal fun numberValue(x: Double): Any = if (x == kotlin.math.floor(x) && kotlin.math.abs(x) < 1e15) x.toLong() else x

// ---- You ----
data class User(val id: String, val email: String, val username: String)

data class Prev(val kg: Double, val reps: Int, val sec: Int, val d: String)

data class Record(val ex: String, val kg: Double, val reps: Int, val sec: Int, val d: String, val prev: Prev? = null) {
    fun toMap(): Map<String, Any?> = buildMap {
        put("ex", ex); put("kg", numberValue(kg)); put("reps", reps.toLong()); put("sec", sec.toLong()); put("d", d)
        if (prev != null) put("prev", mapOf("kg" to numberValue(prev.kg), "reps" to prev.reps.toLong(), "sec" to prev.sec.toLong(), "d" to prev.d))
    }

    companion object {
        fun from(m: Map<String, Any?>): Record? {
            val ex = m.text("ex").ifBlank { return null }
            val p = m["prev"] as? Map<*, *>
            @Suppress("UNCHECKED_CAST")
            val prev = (p as? Map<String, Any?>)?.let { Prev(it.dbl("kg"), it.int("reps"), it.int("sec"), it.text("d")) }
            return Record(ex, m.dbl("kg"), m.int("reps"), m.int("sec"), m.text("d"), prev)
        }
    }
}

/** Calorie target settings. */
data class Cal(
    val sex: String = "",
    val age: String = "",
    val type: String = "strength",
    val days: Int = 3,
    val life: String = "desk",
    val goal: String = "maintain",
) {
    fun toMap(): Map<String, Any?> = mapOf("sex" to sex, "age" to age, "type" to type, "days" to days.toLong(), "life" to life, "goal" to goal)

    companion object {
        fun from(m: Map<String, Any?>) = Cal(
            sex = m.text("sex"),
            age = m.text("age"),
            type = m.text("type").ifEmpty { "strength" },
            days = if (m.containsKey("days")) m.int("days").coerceIn(0, 7) else 3,
            life = m.text("life").ifEmpty { "desk" },
            goal = m.text("goal").ifEmpty { "maintain" },
        )
    }
}

/** Your profile, stored as `me` in users/{uid}. */
data class Me(
    val name: String = "",
    val bio: String = "",
    val yrs: String = "",
    val mo: String = "",
    val m: Map<String, String> = emptyMap(),
    val sup: List<String> = emptyList(),
    val fol: List<String> = emptyList(),
    val min: Int = 3,
    val pr: List<Record> = emptyList(),
    val cal: Cal = Cal(),
    val chDone: String = "",
    val fr: List<String> = emptyList(),
) {
    companion object {
        private val USER = Regex("^[a-zA-Z0-9_.]{3,24}$")

        fun from(d: Map<String, Any?>): Me {
            val mm = d.map("m")
            return Me(
                name = d.text("name"),
                bio = d.text("bio"),
                yrs = d.text("yrs"),
                mo = d.text("mo"),
                m = mm.keys.associateWith { mm.text(it) }.filterValues { it.isNotEmpty() },
                sup = d.strings("sup"),
                // follows are usernames; older versions also stored names of sample people
                fol = d.strings("fol").filter { USER.matches(it) },
                min = if (d.containsKey("min")) d.int("min").coerceIn(1, 7) else 3,
                pr = d.maps("pr").mapNotNull { Record.from(it) },
                cal = Cal.from(d.map("cal")),
                chDone = d.text("chDone"),
                fr = d.strings("fr"),
            )
        }
    }
}

// ---- People ----
/** A public card: what friends find when they search. */
data class Person(val uid: String, val n: String, val u: String, val c: String, val chW: String = "") {
    val name: String get() = n.trim().ifEmpty { if (u.isNotEmpty()) "@$u" else "Setmate member" }

    companion object {
        fun from(uid: String, d: Map<String, Any?>) = Person(uid, d.text("n"), d.text("u"), d.text("c"), d.text("chW"))
    }
}

data class BuddyRequest(
    val from: String, val to: String,
    val fromN: String, val fromU: String, val fromC: String,
    val toN: String, val toU: String, val toC: String,
    val at: Long,
) {
    val fromName get() = fromN.trim().ifEmpty { "@$fromU" }
    val toName get() = toN.trim().ifEmpty { "@$toU" }

    companion object {
        fun from(d: Map<String, Any?>) = BuddyRequest(
            d.text("from"), d.text("to"), d.text("fromN"), d.text("fromU"), d.text("fromC"),
            d.text("toN"), d.text("toU"), d.text("toC"), d.long("at"),
        )
    }
}

// ---- Gym check-ins ----
data class Checkin(val day: String, val photo: String, val text: String, val grade: Int, val sh: Boolean) {
    fun toMap(): Map<String, Any?> = mapOf("photo" to photo, "text" to text, "grade" to grade.toLong(), "sh" to sh)

    companion object {
        fun from(day: String, d: Map<String, Any?>) =
            Checkin(day, d.text("photo"), d.text("text"), d.int("grade").coerceIn(0, 10), d.bool("sh"))
    }
}

/** A check-in in the buddy feed, with who it belongs to. */
data class FeedCheckin(val owner: String, val name: String, val color: String, val mine: Boolean, val ck: Checkin) {
    val key get() = "$owner/${ck.day}"
}

data class Reply(val id: String, val uid: String, val n: String, val t: String, val photo: String?, val g: Int, val at: Long, val pending: Boolean = false) {
    companion object {
        fun from(id: String, d: Map<String, Any?>) =
            Reply(id, d.text("uid"), d.text("n").trim().ifEmpty { "Setmate member" }, d.text("t"), (d["photo"] as? String)?.ifEmpty { null }, d.int("g"), d.long("at"))
    }
}

// ---- Shared feed ----
data class Author(val n: String, val u: String, val c: String) {
    fun toMap() = mapOf("n" to n, "u" to u, "c" to c)
}

data class Post(
    val id: String,
    val uid: String,
    val author: Author,
    val title: String,
    val ex: List<String>,
    val good: String,
    val avoid: List<String>,
    val at: Long,
    val rx: Map<String, List<String>>,
    val cc: Int,
    val pending: Boolean = false,
) {
    /** How many people reacted with [emoji] (you included). */
    fun count(emoji: String) = rx.values.count { emoji in it }
    fun mine(uid: String): List<String> = rx[uid].orEmpty()

    companion object {
        fun from(id: String, d: Map<String, Any?>): Post {
            val a = d.map("author")
            val rx = d.map("rx").mapValues { (_, v) -> (v as? List<*>)?.mapNotNull { it as? String }.orEmpty() }
            return Post(
                id, d.text("uid"),
                // someone without a name shows as @username, like everywhere else
                Author(a.text("n").trim().ifEmpty { a.text("u").let { if (it.isNotEmpty()) "@$it" else "Setmate member" } }, a.text("u"), a.text("c")),
                d.text("title"), d.strings("ex"), d.text("good"), d.strings("avoid"),
                d.long("at"), rx, d.int("cc").coerceAtLeast(0),
            )
        }
    }
}

/** A private workout, stored in users/{uid}/workouts: only its owner can read it. */
data class Workout(val id: String, val title: String, val ex: List<String>, val notes: String, val at: Long, val pending: Boolean = false) {
    fun toMap(): Map<String, Any?> = mapOf("title" to title, "ex" to ex, "good" to notes, "at" to at)

    companion object {
        fun from(id: String, d: Map<String, Any?>) =
            Workout(id, d.text("title").ifBlank { "Workout" }, d.strings("ex"), d.text("good"), d.long("at"))
    }
}

data class Comment(val id: String, val uid: String, val n: String, val t: String, val k: Boolean, val at: Long, val pending: Boolean = false) {
    companion object {
        fun from(id: String, d: Map<String, Any?>) = Comment(id, d.text("uid"), d.text("n").trim().ifEmpty { "Setmate member" }, d.text("t"), d["k"] == true || d["k"] == 1L, d.long("at"))
    }
}

// ---- Food log ----
data class FoodEntry(
    val id: String,
    val day: String,
    val meal: String,
    val name: String,
    val qty: Double,
    val unit: String,
    val kcal: Double,
    val protein: Double,
    val carbs: Double,
    val fat: Double,
    val at: Long,
    val pending: Boolean = false,
) {
    /** "150 g" or "2 × egg" */
    val qtyText: String get() = if (unit == "g" || unit == "ml") "${fmt1(qty)} $unit" else "${fmt1(qty)} × $unit"

    fun toMap(): Map<String, Any?> = mapOf(
        "day" to day, "meal" to meal, "name" to name, "qty" to numberValue(qty), "unit" to unit,
        "kcal" to numberValue(kcal), "protein" to numberValue(protein), "carbs" to numberValue(carbs), "fat" to numberValue(fat), "at" to at,
    )

    companion object {
        fun from(id: String, d: Map<String, Any?>) = FoodEntry(
            id, d.text("day"), d.text("meal"), d.text("name"), d.dbl("qty"), d.text("unit"),
            d.dbl("kcal"), d.dbl("protein"), d.dbl("carbs"), d.dbl("fat"), d.long("at"),
        )
    }
}

data class Totals(val kcal: Double = 0.0, val p: Double = 0.0, val c: Double = 0.0, val f: Double = 0.0)

fun List<FoodEntry>.totals() = fold(Totals()) { t, e -> Totals(t.kcal + e.kcal, t.p + e.protein, t.c + e.carbs, t.f + e.fat) }
