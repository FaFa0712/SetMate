package app.setmate

import app.setmate.platform.platform
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.coroutines.cancellation.CancellationException

// Plain rules of the app: dates, colours, search words, calorie targets,
// records and challenges. Written once, used by both apps, and stored in
// exactly the same format the earlier versions used.

// =====================================================================
// DATES: days are "yyyy-mm-dd" strings in local time (also used as ids)
// =====================================================================
private const val DAY_MS = 86_400_000L

/** Days since 1970-01-01 -> year, month (1-12), day. */
fun civilFromDays(days: Long): Triple<Int, Int, Int> {
    val z = days + 719_468
    val era = (if (z >= 0) z else z - 146_096) / 146_097
    val doe = z - era * 146_097
    val yoe = (doe - doe / 1460 + doe / 36_524 - doe / 146_096) / 365
    val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
    val mp = (5 * doy + 2) / 153
    val d = doy - (153 * mp + 2) / 5 + 1
    val m = if (mp < 10) mp + 3 else mp - 9
    val y = yoe + era * 400 + if (m <= 2) 1 else 0
    return Triple(y.toInt(), m.toInt(), d.toInt())
}

fun daysFromCivil(y: Int, m: Int, d: Int): Long {
    val yy = (if (m <= 2) y - 1 else y).toLong()
    val era = (if (yy >= 0) yy else yy - 399) / 400
    val yoe = yy - era * 400
    val doy = (153 * (if (m > 2) m - 3 else m + 9) + 2) / 5 + d - 1
    val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
    return era * 146_097 + doe - 719_468
}

fun isoDay(epochDay: Long): String {
    val (y, m, d) = civilFromDays(epochDay)
    return "$y-${m.toString().padStart(2, '0')}-${d.toString().padStart(2, '0')}"
}

/** "2026-12-04" -> days since 1970, or null if it isn't a date. */
fun epochDay(iso: String): Long? {
    val p = iso.split('-')
    if (p.size != 3) return null
    val y = p[0].toIntOrNull() ?: return null
    val m = p[1].toIntOrNull() ?: return null
    val d = p[2].toIntOrNull() ?: return null
    if (m !in 1..12 || d !in 1..31) return null
    return daysFromCivil(y, m, d)
}

val DAY_RE = Regex("^\\d{4}-\\d{2}-\\d{2}$")

fun localEpochDay(millis: Long = platform.now()): Long =
    floor((millis + platform.utcOffsetMinutes(millis) * 60_000L).toDouble() / DAY_MS).toLong()

fun today(): String = isoDay(localEpochDay())
fun dayOffset(day: String, by: Int): String = isoDay((epochDay(day) ?: localEpochDay()) + by)
fun daysAgo(day: String): Long = localEpochDay() - (epochDay(day) ?: Long.MIN_VALUE / 2)
fun localHour(): Int {
    val ms = platform.now()
    val local = ms + platform.utcOffsetMinutes(ms) * 60_000L
    return (((local % DAY_MS) + DAY_MS) % DAY_MS / 3_600_000L).toInt()
}

/** 0 = Monday ... 6 = Sunday. */
fun weekday(epochDay: Long): Int = (((epochDay + 3) % 7 + 7) % 7).toInt()

/** Monday of this week, e.g. "2026-11-30": challenges change every Monday. */
fun weekKey(): String = localEpochDay().let { isoDay(it - weekday(it)) }

val MONTHS = listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")
val WEEKDAYS = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")

/** "Fri 4 Dec" */
fun shortDate(day: String): String {
    val e = epochDay(day) ?: return day
    val (_, m, d) = civilFromDays(e)
    return "${WEEKDAYS[weekday(e)].take(3)} $d ${MONTHS[m - 1].take(3)}"
}

/** "Friday 4 December" */
fun longDate(day: String): String {
    val e = epochDay(day) ?: return day
    val (_, m, d) = civilFromDays(e)
    return "${WEEKDAYS[weekday(e)]} $d ${MONTHS[m - 1]}"
}

/** "Today", "Yesterday" or "Fri 4 Dec" */
fun dayLabel(day: String): String = when (day) {
    today() -> "Today"
    dayOffset(today(), -1) -> "Yesterday"
    else -> shortDate(day)
}

/** "Just now", "5m", "3h", "Yesterday", "3 days ago", "4 Dec" */
fun since(ms: Long, now: Long = platform.now()): String {
    val m = (now - ms) / 60_000
    if (m < 1) return "Just now"
    if (m < 60) return "${m}m"
    val h = m / 60
    if (h < 24) return "${h}h"
    val d = h / 24
    if (d == 1L) return "Yesterday"
    if (d < 7) return "$d days ago"
    val (_, mo, dd) = civilFromDays(localEpochDay(ms))
    return "$dd ${MONTHS[mo - 1].take(3)}"
}

/** How many different days in [days] fall in the last 7 days (today included). */
fun gymDays7(days: Collection<String>): Int = days.toSet().count { daysAgo(it) in 0..6 }

fun greeting(): String = localHour().let { h ->
    when {
        h < 5 -> "Late night"
        h < 12 -> "Good morning"
        h < 18 -> "Good afternoon"
        else -> "Good evening"
    }
}

// =====================================================================
// PEOPLE: colour, public card and search words
// =====================================================================
/** The colours stored on cards and posts (kept for older versions of the app). */
val STORED_COLORS = listOf("#8B5CF6", "#2F855A", "#E0527A", "#3B82C4", "#E08A1E", "#1F9D8A", "#7C3AED")

/** Same as the web's [...id].reduce((h, ch) => (h * 31 + ch.charCodeAt(0)) >>> 0, 7) % 7 */
fun colorFor(id: String): String {
    var h = 7L
    for (ch in id) h = (h * 31 + ch.code) and 0xFFFFFFFFL
    return STORED_COLORS[(h % STORED_COLORS.size).toInt()]
}

private val ACCENTS: Map<Char, String> = buildMap {
    fun put(chars: String, plain: String) = chars.forEach { put(it, plain) }
    put("àáâãäåāăą", "a"); put("çćĉċč", "c"); put("ďđ", "d"); put("èéêëēĕėęě", "e")
    put("ĝğġģ", "g"); put("ĥħ", "h"); put("ìíîïĩīĭįı", "i"); put("ĵ", "j"); put("ķ", "k")
    put("ĺļľŀł", "l"); put("ñńņňŉ", "n"); put("òóôõöøōŏő", "o"); put("ŕŗř", "r")
    put("śŝşšș", "s"); put("ţťŧț", "t"); put("ùúûüũūŭůűų", "u"); put("ŵ", "w")
    put("ýÿŷ", "y"); put("źżž", "z"); put("ß", "ss"); put("æ", "ae"); put("œ", "oe")
    put("þ", "th"); put("ð", "d")
}

/** "ștefan bălan" -> "stefan balan": lets people search without accents. */
fun fold(s: String): String {
    if (s.all { it.code < 128 }) return s
    val b = StringBuilder(s.length)
    for (c in s) b.append(ACCENTS[c] ?: c)
    return b.toString()
}

private val SPACES = Regex("\\s+")

/** Every word of the name and username, lowercase (username parts split at . and _). */
fun cardWords(username: String, name: String): List<String> =
    "$name $username ${username.replace(Regex("[._]"), " ")}".lowercase().split(SPACES).filter { it.isNotEmpty() }

/**
 * The start (2-15 letters) of every word of the name and username, with and
 * without accents, so "pop" finds "Ana Pop", "lifts" finds "@ana_lifts" and
 * "stefan" finds "Ștefan".
 */
fun searchWords(username: String, name: String): List<String> {
    val words = cardWords(username, name)
    val kw = LinkedHashSet<String>()
    for (w in words) for (i in 2..min(w.length, 15)) kw.add(w.take(i))
    for (w in words.map(::fold)) for (i in 2..min(w.length, 15)) kw.add(w.take(i))
    return kw.take(120)
}

/** The public card used to find friends (no email or other private data). */
fun publicCard(username: String, name: String, id: String, chW: String = ""): Map<String, Any?> {
    val n = name.trim().take(40)
    return mapOf(
        "u" to username, "ul" to username.lowercase(), "n" to n, "nl" to n.lowercase(),
        "kw" to searchWords(username, n), "c" to colorFor(id), "chW" to chW,
    )
}

/** True when every word typed matches the start of a word of the person's name or username. */
fun matchesSearch(query: String, username: String, name: String): Boolean {
    val words = cardWords(username, name).map(::fold)
    val typed = fold(query.trim().lowercase().removePrefix("@")).split(SPACES).filter { it.isNotEmpty() }
    return typed.isNotEmpty() && typed.all { t -> words.any { it.startsWith(t) } }
}

val USERNAME = Regex("^[a-zA-Z0-9_.]{3,24}$")

/** "@Maya_Lifts " -> "Maya_Lifts", or an explanation of what's wrong. */
fun cleanUsername(raw: String): Result<String> {
    val u = raw.trim().removePrefix("@")
    return if (USERNAME.matches(u)) Result.success(u) else Result.failure(IllegalArgumentException("Username needs 3–24 letters, numbers, dots or underscores"))
}

// =====================================================================
// WEEKLY CHALLENGES: the same one for everyone in the group, new every Monday
// =====================================================================
val CHALLENGES = listOf(
    "Add one extra gym day this weekend.",
    "Do 50 push-ups before your next session.",
    "Hold a plank for two minutes.",
    "Try a workout you’ve never done before.",
    "Bring a buddy to your next session.",
    "Do 30 minutes of cardio.",
    "Add one extra set to every exercise.",
    "Finish with a 10-minute stretch.",
)

fun challengeFor(id: String, week: String = weekKey()): String {
    var h = 11L
    for (ch in id + week) h = (h * 31 + ch.code) and 0xFFFFFFFFL
    return CHALLENGES[(h % CHALLENGES.size).toInt()]
}

// =====================================================================
// EXERCISES: names in posts, suggestions while typing
// =====================================================================
/** "Bench press 4×8" -> "Bench press" */
fun cleanExercise(s: String): String = s.replace(Regex("\\s+\\d+\\s*[×x].*$", RegexOption.IGNORE_CASE), "").trim()

/** "Bench press 4x8" -> ("Bench press", "4×8"); "Plank" -> ("Plank", "") */
fun exerciseParts(x: String): Pair<String, String> {
    val m = Regex("\\s+(\\d+\\s*[×x]\\s*\\S+)\\s*$", RegexOption.IGNORE_CASE).find(x) ?: return x to ""
    return x.substring(0, m.range.first) to m.groupValues[1].replace(Regex("\\s*[×x]\\s*", RegexOption.IGNORE_CASE), "×")
}

/** "Bench press" + 4 sets + "8" -> "Bench press 4×8" */
fun exerciseLine(name: String, sets: String, reps: String): String {
    val s = sets.trim().toIntOrNull()
    val r = reps.trim()
    return name + if (s != null && s > 0 && r.isNotEmpty()) " $s×$r" else ""
}

/** About how long a workout takes: 2.5 minutes a set, at least 10. */
fun workoutMinutes(ex: List<String>): Int {
    val sets = ex.sumOf { exerciseParts(it).second.substringBefore('×').toIntOrNull() ?: 3 }
    return max(10, ((sets * 2.5) / 5).roundToInt() * 5)
}

/** "Romanian deadlift" -> "romanian-deadlift" (the animation's file name). */
fun slug(n: String): String = n.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')

fun guideFor(name: String): Guide? {
    val n = name.lowercase()
    return GUIDES.firstOrNull { g -> g.keys.any { n.contains(it) } }
}

/** Up to 6 exercise names for what's typed: starts-with first, then word starts, then anywhere. */
fun suggestExercises(typed: String, extra: List<String> = emptyList()): List<String> {
    val q = typed.trim().lowercase()
    if (q.isEmpty()) return emptyList()
    val all = LinkedHashMap<String, String>()
    (extra + GUIDES.map { it.name } + COMMON_EXERCISES).forEach { val k = it.lowercase(); if (k !in all) all[k] = it }
    fun rank(n: String): Int {
        val l = n.lowercase()
        return when {
            l.startsWith(q) -> 0
            l.split(Regex("[\\s-]+")).any { it.startsWith(q) } -> 1
            l.contains(q) -> 2
            else -> 9
        }
    }
    return all.values.map { it to rank(it) }.filter { it.second < 9 }
        .sortedWith(compareBy<Pair<String, Int>> { it.second }.thenBy { it.first.lowercase() })
        .take(6).map { it.first }
}

// =====================================================================
// FOOD: portions, totals and daily targets
// =====================================================================
fun r1(x: Double) = (x * 10).roundToInt() / 10.0

/** A food entry for [qty] pieces (if [pieces]) or grams/ml, in the stored format. */
fun portion(f: Food, qty: Double, pieces: Boolean): FoodPortion {
    val usePieces = pieces && f.pc != null
    val k = (if (usePieces) qty * f.pc else qty) / 100
    return FoodPortion(f.n, qty, if (usePieces) f.pn!! else f.u, r1(f.kcal * k), r1(f.p * k), r1(f.c * k), r1(f.f * k))
}

data class FoodPortion(val name: String, val qty: Double, val unit: String, val kcal: Double, val protein: Double, val carbs: Double, val fat: Double)

data class Targets(val bmr: Int, val tdee: Int, val kcal: Int, val p: Int, val c: Int, val f: Int)

/**
 * Daily targets: Mifflin-St Jeor for resting energy, times an activity factor from
 * workout type, gym days per week and daily life, then adjusted for the goal.
 */
fun targets(sex: String, age: Double, heightCm: Double, weightKg: Double, type: String, days: Int, life: String, goal: String): Targets? {
    if (!(weightKg > 0 && heightCm > 0 && age > 0) || sex.isEmpty()) return null
    val bmr = 10 * weightKg + 6.25 * heightCm - 5 * age + if (sex == "m") 5 else -161
    val perDay = mapOf("strength" to 0.045, "hiit" to 0.065, "cardio" to 0.06, "endurance" to 0.075, "mixed" to 0.055)[type] ?: 0.045
    val lifeAdd = mapOf("desk" to 0.0, "feet" to 0.1, "active" to 0.2)[life] ?: 0.0
    val tdee = bmr * min(2.1, 1.2 + lifeAdd + days * perDay)
    var kcal = when (goal) {
        "lose" -> tdee - min(750.0, tdee * 0.2)
        "gain" -> tdee + min(400.0, tdee * 0.1)
        "perf" -> tdee * 1.05
        else -> tdee
    }
    kcal = max(kcal, if (sex == "m") 1500.0 else 1200.0)
    val k = jsRound(kcal / 10) * 10
    val pk = when (goal) { "lose" -> 2.2; "gain" -> 1.8; "perf" -> if (type == "endurance") 1.4 else 1.6; else -> 1.6 }
    val p = jsRound(weightKg * pk)
    val f = jsRound(max(weightKg * 0.6, k * (if (type == "endurance") 0.22 else 0.27) / 9))
    val c = jsRound(max(0.0, (k - p * 4.0 - f * 9.0) / 4))
    return Targets(jsRound(bmr), jsRound(tdee / 10) * 10, k, p, c, f)
}

/** Math.round from JavaScript (halves go up), so targets match earlier versions exactly. */
fun jsRound(x: Double): Int = floor(x + 0.5).toInt()

/** Breakfast before 11, lunch until 15, dinner 17-22, otherwise a snack. */
fun mealNow(): String = localHour().let { h ->
    when {
        h < 11 -> "breakfast"
        h < 15 -> "lunch"
        h in 17..21 -> "dinner"
        else -> "snack"
    }
}

fun fmt1(x: Double): String {
    val r = r1(x)
    return if (r == floor(r)) r.toLong().toString() else r.toString()
}

// =====================================================================
// PERSONAL RECORDS
// =====================================================================
/** Score to compare two records of one exercise: estimated 1-rep max, else reps, else time. */
fun prScore(kg: Double, reps: Int, sec: Int): Double = when {
    kg > 0 -> kg * (1 + (if (reps > 0) reps else 1) / 30.0)
    reps > 0 -> reps.toDouble()
    else -> sec.toDouble()
}

fun mmss(s: Int) = "${s / 60}:${(s % 60).toString().padStart(2, '0')}"

fun prText(kg: Double, reps: Int, sec: Int): String = when {
    kg > 0 -> fmt1(kg) + " kg" + if (reps > 0) " × $reps" else ""
    reps > 0 -> "$reps reps"
    else -> mmss(sec)
}

/** Any number stored as a number or as text ("80", 80, 80.5) -> Double. */
fun num(x: Any?): Double = when (x) {
    is Number -> x.toDouble()
    is String -> x.trim().replace(',', '.').toDoubleOrNull() ?: 0.0
    else -> 0.0
}

fun Double.isWhole() = abs(this - floor(this)) < 1e-9

/**
 * Runs [block] and ignores a failure (for best-effort work such as tidying up),
 * but never swallows cancellation, so a closed screen's work really stops.
 */
inline fun quietly(block: () -> Unit) {
    try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Throwable) {
    }
}
