package app.setmate

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.roundToInt

private fun num(x: Any?): Double = when (x) { is Number -> x.toDouble(); is String -> x.toDoubleOrNull() ?: 0.0; else -> 0.0 }

fun myTargets(st: AppState): Targets? {
    val c = st.sub("cal"); val m = st.sub("m")
    return targets(c["sex"] as? String ?: "", num(c["age"]), num(m["height"]), num(m["weight"]),
        c["type"] as? String ?: "strength", num(c["days"] ?: 3).toInt(), c["life"] as? String ?: "desk", c["goal"] as? String ?: "maintain")
}

@Composable
fun FoodScreen(st: AppState) {
    var sub by remember { mutableStateOf(0) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        SegTabs(listOf("Food log", "My targets"), sub) { sub = it }
        if (sub == 0) FoodLog(st) { sub = 1 } else TargetsForm(st)
    }
}

@Composable
fun FoodLog(st: AppState, openTargets: () -> Unit) {
    var day by remember { mutableStateOf(today()) }
    val entries = remember { mutableStateListOf<Entry>() }
    var adding by remember { mutableStateOf<String?>(null) } // meal being added to
    var tick by remember { mutableStateOf(0) }
    LaunchedEffect(day, tick) { st.run { val l = Repo.food(day); entries.clear(); entries.addAll(l) } }

    Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        GhostButton("‹") { day = dayOffset(day, -1) }
        Text(when (day) { today() -> "Today"; dayOffset(today(), -1) -> "Yesterday"; else -> day }, Modifier.weight(1f),
            color = P.ink, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        GhostButton("›") { if (day < today()) day = dayOffset(day, 1) }
    }

    val k = entries.sumOf { it.kcal }; val p = entries.sumOf { it.p }; val c = entries.sumOf { it.c }; val f = entries.sumOf { it.f }
    val t = myTargets(st)
    Card(padding = 18.dp) {
        if (t == null) {
            Text("${k.roundToInt()} kcal eaten", color = P.ink, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            Hint("Set your body stats, workouts and goal to get a daily calorie target.", Modifier.padding(vertical = 8.dp))
            PillButton("Set my targets", onClick = openTargets)
        } else {
            val left = t.kcal - k
            val rows = listOf(Triple("Calories", k to t.kcal, Violet), Triple("Protein", p to t.p, Mint), Triple("Carbs", c to t.c, Lavender), Triple("Fat", f to t.f, Green))
            Row(verticalAlignment = Alignment.CenterVertically) {
                // four rings around one centre: calories, protein, carbs, fat
                ConcentricRings(rows.map { (_, v, col) -> (v.first / v.second).toFloat() to if (col == Violet && left < 0) P.bad else col }, 136.dp) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${abs(left).roundToInt()}", color = P.ink, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text(if (left < 0) "kcal over" else "kcal left", color = P.mut, fontSize = 10.sp)
                    }
                }
                Column(Modifier.weight(1f).padding(start = 16.dp)) {
                    rows.forEach { (n, v, col) ->
                        Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(10.dp).clip(CircleShape).background(col))
                            Text(n, color = P.mut, fontSize = 14.sp, modifier = Modifier.weight(1f).padding(start = 8.dp))
                            Text("${v.first.roundToInt()} / ${v.second}", color = P.ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        }
                    }
                }
            }
        }
    }
    MEALS.forEach { (key, name) ->
        val es = entries.filter { it.meal == key }
        Card {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(name, color = P.ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                if (es.isNotEmpty()) Hint("${es.sumOf { it.kcal }.roundToInt()} kcal  ")
                GhostButton("+ Add") { adding = key }
            }
            es.forEach { e ->
                Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(e.name, color = P.ink, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        Hint("${if (e.unit == "g" || e.unit == "ml") "${e.qty.roundToInt()} ${e.unit}" else "${e.qty} × ${e.unit}"} · P ${e.p.roundToInt()} · C ${e.c.roundToInt()} · F ${e.f.roundToInt()}")
                    }
                    Text("${e.kcal.roundToInt()}", color = P.ink, fontWeight = FontWeight.SemiBold)
                    TextButton({ entries.remove(e); st.run { Repo.removeFood(e.id) } }) { Text("×", color = P.mut, fontSize = 18.sp) }
                }
            }
        }
    }
    adding?.let { meal -> AddFoodDialog(st, day, meal, { adding = null }) { adding = null; tick++ } }
}

@Composable
fun AddFoodDialog(st: AppState, day: String, meal: String, onClose: () -> Unit, onAdded: () -> Unit) {
    var q by remember { mutableStateOf("") }
    var pick by remember { mutableStateOf<Food?>(null) }
    var qty by remember { mutableStateOf("") }
    var pieces by remember { mutableStateOf(true) }
    AlertDialog(onClose, title = { Text(pick?.n ?: "Add food") }, text = {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            val f = pick
            if (f == null) {
                Field(q, { q = it }, "Search foods")
                FOODS.filter { it.n.contains(q.trim(), true) }.forEach { food ->
                    Row(Modifier.fillMaxWidth().clip(CircleShape).clickable { pick = food; pieces = food.pc != null; qty = if (food.pc != null) "1" else "100" }
                        .padding(horizontal = 6.dp, vertical = 10.dp)) {
                        Text(food.n, color = P.ink, modifier = Modifier.weight(1f), fontSize = 14.sp)
                        Hint("${food.kcal.roundToInt()} kcal / 100 ${food.u}")
                    }
                }
            } else {
                Field(qty, { qty = it }, if (pieces && f.pc != null) "How many (${f.pn}, ${f.pc} ${f.u} each)" else "How much (${f.u})", number = true)
                if (f.pc != null) Row { Chip(f.pn ?: "pieces", pieces) { pieces = true; qty = "1" }; Chip(if (f.u == "ml") "ml" else "grams", !pieces) { pieces = false; qty = "100" } }
                val pt = portion(f, qty.toDoubleOrNull() ?: 0.0, pieces)
                Text("${num(pt["kcal"]).roundToInt()} kcal · P ${num(pt["protein"]).roundToInt()} · C ${num(pt["carbs"]).roundToInt()} · F ${num(pt["fat"]).roundToInt()}",
                    color = P.ok, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
            }
        }
    }, confirmButton = {
        val f = pick
        if (f != null) TextButton({
            val n = qty.toDoubleOrNull() ?: 0.0
            if (n <= 0) st.toast("Enter how much you ate")
            else st.run { val pending = Repo.addFood(day, meal, portion(f, n, pieces)); st.toast("Added" + if (pending) " (it syncs when you’re back online)" else ""); onAdded() }
        }) { Text("Add", color = P.act) }
    }, dismissButton = { TextButton({ if (pick != null) pick = null else onClose() }) { Text(if (pick != null) "Back" else "Close") } })
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TargetsForm(st: AppState) {
    val c = st.sub("cal"); val m = st.sub("m")
    fun cal(key: String, v: Any?) = st.saveMe(mapOf("cal" to c + (key to v)))
    Label("About you")
    Row { Chip("Female", c["sex"] == "f") { cal("sex", "f") }; Chip("Male", c["sex"] == "m") { cal("sex", "m") } }
    Row {
        Field((c["age"] ?: "").toString(), { cal("age", it.take(3)) }, "Age", Modifier.weight(1f).padding(end = 6.dp), number = true)
        Field((m["height"] ?: "").toString(), { st.saveMe(mapOf("m.height" to it.take(5))) }, "Height cm", Modifier.weight(1f).padding(end = 6.dp), number = true)
        Field((m["weight"] ?: "").toString(), { st.saveMe(mapOf("m.weight" to it.take(5))) }, "Weight kg", Modifier.weight(1f), number = true)
    }
    Label("Your workouts")
    FlowRow { WORKOUT_TYPES.forEach { (k, n) -> Chip(n, (c["type"] ?: "strength") == k) { cal("type", k) } } }
    val days = num(c["days"] ?: 3).toInt()
    Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Workouts per week", color = P.ink, modifier = Modifier.weight(1f))
        GhostButton("−") { cal("days", (days - 1).coerceAtLeast(0)) }
        Text("$days", color = P.ink, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(36.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        GhostButton("+") { cal("days", (days + 1).coerceAtMost(7)) }
    }
    FlowRow { LIFE.forEach { (k, n) -> Chip(n, (c["life"] ?: "desk") == k) { cal("life", k) } } }
    Label("Your goal")
    FlowRow { GOALS.forEach { (k, n) -> Chip(n, (c["goal"] ?: "maintain") == k) { cal("goal", k) } } }
    val t = myTargets(st)
    Spacer(Modifier.heightIn(min = 8.dp))
    if (t == null) Hint("Add your sex, age, height and weight to see your targets.")
    else Card(padding = 18.dp) {
        Text("${t.kcal}", color = P.ink, fontSize = 34.sp, fontWeight = FontWeight.Bold)
        Hint("kcal per day · you burn about ${t.tdee} (${t.bmr} at rest)")
        Row(Modifier.padding(top = 12.dp)) {
            listOf(Triple("Protein", t.p, Mint), Triple("Carbs", t.c, Lavender), Triple("Fat", t.f, Green)).forEach { (n, g, col) ->
                Column(Modifier.weight(1f).padding(end = 6.dp).clip(CircleShape).background(P.panel).padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("$g g", color = col.takeIf { it != Lavender } ?: P.act, fontWeight = FontWeight.Bold)
                    Hint(n)
                }
            }
        }
        Hint("An estimate, not medical advice. Check your weight weekly and adjust by 100–200 kcal.", Modifier.padding(top = 10.dp))
    }
    Spacer(Modifier.heightIn(min = 16.dp))
}

