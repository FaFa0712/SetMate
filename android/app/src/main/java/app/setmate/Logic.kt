package app.setmate

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

// Plain logic, the same rules as the web app (public/app.js, public/firebase.js),
// so both apps read and write the same data the same way.

// ---- Public card: colour and search words (firebase.js publicCard / searchWords) ----
private val COLORS = listOf("#8B5CF6", "#2F855A", "#E0527A", "#3B82C4", "#E08A1E", "#1F9D8A", "#7C3AED")

fun colorFor(id: String): String {
    var h = 7L
    for (ch in id) h = (h * 31 + ch.code) and 0xFFFFFFFFL // same as JS ">>> 0"
    return COLORS[(h % COLORS.size).toInt()]
}

fun searchWords(username: String, name: String): List<String> {
    val words = "$name $username ${username.replace(Regex("[._]"), " ")}".lowercase()
        .split(Regex("\\s+")).filter { it.isNotEmpty() }
    val kw = LinkedHashSet<String>()
    for (w in words) for (i in 2..min(w.length, 15)) kw.add(w.take(i))
    return kw.take(120)
}

fun publicCard(username: String, name: String, id: String, chW: String = ""): Map<String, Any> {
    val n = name.take(40)
    return mapOf(
        "u" to username, "ul" to username.lowercase(), "n" to n, "nl" to n.lowercase(),
        "kw" to searchWords(username, n), "c" to colorFor(id), "chW" to chW,
    )
}

val USERNAME = Regex("^[a-zA-Z0-9_.]{3,24}$")

// ---- Dates ----
fun today(): String = LocalDate.now().toString()
fun dayOffset(day: String, by: Long): String = LocalDate.parse(day).plusDays(by).toString()
fun weekKey(): String = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toString()
fun daysAgo(day: String): Long = LocalDate.parse(day).until(LocalDate.now()).days.toLong()
fun gymDays7(days: Collection<String>): Int = days.toSet().count { runCatching { daysAgo(it) in 0..6 }.getOrDefault(false) }

fun since(ms: Long, now: Long = System.currentTimeMillis()): String {
    val m = (now - ms) / 60000
    if (m < 1) return "Just now"
    if (m < 60) return "${m}m"
    val h = m / 60
    if (h < 24) return "${h}h"
    val d = h / 24
    return if (d == 1L) "Yesterday" else if (d < 7) "$d days ago" else "${d / 7}w ago"
}

// ---- Weekly challenge: the same one for everyone in the group (buddies section) ----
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

// ---- Exercises: suggestions while typing, and "Bench press 4×8" -> name + sets ----
val EXERCISES = listOf(
    "Bench press", "Incline dumbbell press", "Overhead press", "Lateral raise", "Triceps pushdown",
    "Goblet squat", "Romanian deadlift", "Lunge", "Leg press", "Calf raise", "Pull-up",
    "Seated cable row", "Face pull", "Dead bug", "Plank",
    "Back squat", "Front squat", "Bulgarian split squat", "Hack squat", "Deadlift", "Sumo deadlift",
    "Hip thrust", "Glute bridge", "Leg extension", "Lying leg curl", "Seated leg curl", "Hip abduction",
    "Step-up", "Box jump", "Push-up", "Dips", "Chest fly", "Cable fly", "Pec deck", "Decline bench press",
    "Dumbbell bench press", "Arnold press", "Front raise", "Reverse fly", "Upright row", "Shrugs",
    "Barbell row", "Dumbbell row", "T-bar row", "Lat pulldown", "Chin-up", "Bicep curl", "Hammer curl",
    "Preacher curl", "Skull crushers", "Overhead triceps extension", "Cable kickback", "Kettlebell swing",
    "Farmer’s walk", "Russian twist", "Crunches", "Hanging leg raise", "Side plank", "Mountain climbers",
    "Burpees", "Battle ropes", "Rowing machine", "Treadmill running", "Stationary bike", "Stair climber",
    "Jump rope",
)

fun suggest(q: String): List<String> {
    val s = q.trim().lowercase()
    if (s.isEmpty()) return emptyList()
    fun rank(n: String): Int {
        val l = n.lowercase()
        return when {
            l.startsWith(s) -> 0
            l.split(Regex("[\\s-]+")).any { it.startsWith(s) } -> 1
            l.contains(s) -> 2
            else -> 9
        }
    }
    return EXERCISES.map { it to rank(it) }.filter { it.second < 9 }
        .sortedWith(compareBy({ it.second }, { it.first })).take(6).map { it.first }
}

fun exerciseParts(x: String): Pair<String, String> {
    val m = Regex("\\s+(\\d+\\s*[×x]\\s*\\S+)\\s*$", RegexOption.IGNORE_CASE).find(x)
        ?: return x to ""
    return x.substring(0, m.range.first) to m.groupValues[1].replace(Regex("\\s*[×x]\\s*", RegexOption.IGNORE_CASE), "×")
}

// ---- Food (values per 100 g or 100 ml; pc = grams in one piece) ----
data class Food(val n: String, val kcal: Double, val p: Double, val c: Double, val f: Double, val pc: Int? = null, val pn: String? = null, val u: String = "g")

val FOODS = listOf(
    Food("Chicken breast (cooked)", 165.0, 31.0, 0.0, 3.6),
    Food("Salmon (cooked)", 208.0, 20.0, 0.0, 13.0, 125, "fillet"),
    Food("Lean beef mince 5% (cooked)", 176.0, 26.0, 0.0, 8.0),
    Food("Tuna (canned in water)", 116.0, 26.0, 0.0, 1.0, 112, "can"),
    Food("Eggs", 143.0, 12.6, 0.7, 9.5, 50, "egg"),
    Food("Egg whites", 52.0, 11.0, 0.7, 0.2),
    Food("Greek yogurt 0%", 59.0, 10.0, 3.6, 0.4, 170, "pot"),
    Food("Cottage cheese", 98.0, 11.0, 3.4, 4.3),
    Food("Milk (semi-skimmed)", 46.0, 3.4, 4.8, 1.7, 250, "glass", "ml"),
    Food("Whey protein", 400.0, 80.0, 8.0, 6.0, 30, "scoop"),
    Food("Protein bar", 350.0, 30.0, 35.0, 10.0, 60, "bar"),
    Food("Tofu (firm)", 144.0, 17.0, 3.0, 9.0),
    Food("Lentils (cooked)", 116.0, 9.0, 20.0, 0.4),
    Food("Chickpeas (cooked)", 164.0, 8.9, 27.0, 2.6),
    Food("White rice (cooked)", 130.0, 2.7, 28.0, 0.3),
    Food("Brown rice (cooked)", 123.0, 2.7, 26.0, 1.0),
    Food("Pasta (cooked)", 158.0, 5.8, 31.0, 0.9),
    Food("Quinoa (cooked)", 120.0, 4.4, 21.0, 1.9),
    Food("Oats", 389.0, 17.0, 66.0, 7.0, 40, "bowl"),
    Food("Granola", 471.0, 10.0, 64.0, 20.0),
    Food("Wholegrain bread", 247.0, 13.0, 41.0, 3.4, 35, "slice"),
    Food("Potatoes (boiled)", 87.0, 1.9, 20.0, 0.1),
    Food("Sweet potato (baked)", 90.0, 2.0, 21.0, 0.2, 150, "potato"),
    Food("Banana", 89.0, 1.1, 23.0, 0.3, 120, "banana"),
    Food("Apple", 52.0, 0.3, 14.0, 0.2, 180, "apple"),
    Food("Orange", 47.0, 0.9, 12.0, 0.1, 150, "orange"),
    Food("Blueberries", 57.0, 0.7, 14.0, 0.3),
    Food("Broccoli", 34.0, 2.8, 7.0, 0.4),
    Food("Spinach", 23.0, 2.9, 3.6, 0.4),
    Food("Mixed salad", 17.0, 1.2, 3.0, 0.2),
    Food("Avocado", 160.0, 2.0, 9.0, 15.0, 150, "avocado"),
    Food("Hummus", 166.0, 8.0, 14.0, 10.0),
    Food("Olive oil", 884.0, 0.0, 0.0, 100.0, 14, "tbsp"),
    Food("Peanut butter", 588.0, 25.0, 20.0, 50.0, 16, "tbsp"),
    Food("Almonds", 579.0, 21.0, 22.0, 50.0),
    Food("Cheddar cheese", 403.0, 25.0, 1.3, 33.0),
    Food("Dark chocolate 70%", 598.0, 7.8, 46.0, 43.0),
    Food("Pizza", 266.0, 11.0, 33.0, 10.0, 107, "slice"),
    Food("French fries", 312.0, 3.4, 41.0, 15.0),
    Food("Orange juice", 45.0, 0.7, 10.0, 0.2, 250, "glass", "ml"),
    Food("Cola", 42.0, 0.0, 10.6, 0.0, 330, "can", "ml"),
    Food("Beer", 43.0, 0.5, 3.6, 0.0, 500, "pint", "ml"),
)

val MEALS = listOf("breakfast" to "Breakfast", "lunch" to "Lunch", "dinner" to "Dinner", "snack" to "Snacks")
val WORKOUT_TYPES = listOf("strength" to "Strength", "hiit" to "HIIT", "cardio" to "Cardio", "endurance" to "Endurance", "mixed" to "Mixed")
val GOALS = listOf("lose" to "Lose fat", "maintain" to "Maintain", "gain" to "Build muscle", "perf" to "Performance")
val LIFE = listOf("desk" to "Mostly sitting", "feet" to "On my feet a lot", "active" to "Physical job")

private fun r1(x: Double) = (x * 10).roundToInt() / 10.0

/** A food entry for [qty] pieces (if [pieces]) or grams/ml, as saved in Firestore. */
fun portion(f: Food, qty: Double, pieces: Boolean): Map<String, Any> {
    val k = (if (pieces && f.pc != null) qty * f.pc else qty) / 100
    return mapOf(
        "name" to f.n, "qty" to qty, "unit" to (if (pieces && f.pn != null) f.pn else f.u),
        "kcal" to r1(f.kcal * k), "protein" to r1(f.p * k), "carbs" to r1(f.c * k), "fat" to r1(f.f * k),
    )
}

data class Targets(val bmr: Int, val tdee: Int, val kcal: Int, val p: Int, val c: Int, val f: Int)

/** Daily targets (Mifflin-St Jeor), the same formula as the web app's targets(). */
fun targets(sex: String, age: Double, heightCm: Double, weightKg: Double, type: String, days: Int, life: String, goal: String): Targets? {
    if (weightKg <= 0 || heightCm <= 0 || age <= 0 || sex.isEmpty()) return null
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
    val k = (kcal / 10).roundToInt() * 10
    val pk = when (goal) { "lose" -> 2.2; "gain" -> 1.8; "perf" -> if (type == "endurance") 1.4 else 1.6; else -> 1.6 }
    val p = (weightKg * pk).roundToInt()
    val f = max(weightKg * 0.6, k * (if (type == "endurance") 0.22 else 0.27) / 9).roundToInt()
    val c = max(0.0, (k - p * 4.0 - f * 9.0) / 4).roundToInt()
    return Targets(bmr.roundToInt(), (tdee / 10).roundToInt() * 10, k, p, c, f)
}
