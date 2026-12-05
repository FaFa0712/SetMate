package app.setmate.ui

import app.setmate.quietly
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.setmate.AppModel
import app.setmate.FOODS
import app.setmate.Food
import app.setmate.GOALS
import app.setmate.GOAL_WHY
import app.setmate.LIFE
import app.setmate.MEALS
import app.setmate.QuoteBlock
import app.setmate.Screen
import app.setmate.Sheet
import app.setmate.WORKOUT_TYPES
import app.setmate.data.FoodEntry
import app.setmate.data.totals
import app.setmate.dayLabel
import app.setmate.fmt1
import app.setmate.jsRound
import app.setmate.mealNow
import app.setmate.num
import app.setmate.portion
import app.setmate.row
import app.setmate.today
import kotlinx.coroutines.launch
import kotlin.math.abs

@Composable
fun FoodScreen(model: AppModel, list: LazyListState, padding: PaddingValues) {
    if (model.user == null) return
    LaunchedEffect(model.foodDay) { model.ensureFood(model.foodDay) }
    Screen(list, padding) {
        row("title") {
            Txt("Food", Ty.display, modifier = Modifier.semantics { heading() })
            Gap(4.dp)
            Txt("What you eat, against targets for your training.", Ty.body, C.muted)
            Gap(18.dp)
            Segmented(listOf("log" to "Food log", "goal" to "My targets"), model.foodView, { model.foodView = it })
            Gap(16.dp)
        }
        if (model.foodView == "goal") {
            row("targets") { TargetsView(model) }
            return@Screen
        }
        val day = model.foodDay
        val entries = model.food[day]
        row("daynav") {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconBtn(Icons.Left, "Previous day", { model.moveFoodDay(-1) }, bg = C.ink.copy(alpha = 0.07f))
                Txt(dayLabel(day), Ty.heading, modifier = Modifier.weight(1f), align = TextAlign.Center)
                IconBtn(Icons.Right, "Next day", { model.moveFoodDay(1) }, bg = C.ink.copy(alpha = 0.07f), enabled = day < today())
            }
            Gap(14.dp)
        }
        if (entries == null) {
            row("loading") { Placeholder(200.dp) }
            return@Screen
        }
        row("summary") {
            Summary(model, entries)
            Gap(10.dp)
            QuoteBlock(model, "food", "food")
            Gap(6.dp)
        }
        MEALS.forEach { (key, name) -> row("meal-$key") { MealBlock(model, key, name, entries.filter { it.meal == key }); Gap(12.dp) } }
    }
}

@Composable
private fun Summary(model: AppModel, entries: List<FoodEntry>) {
    val t = entries.totals()
    val g = model.targets()
    if (g == null) {
        Block(padding = 20.dp) {
            Row(verticalAlignment = Alignment.Bottom) {
                Txt("${jsRound(t.kcal)}", Ty.display.copy(fontSize = 44.sp, lineHeight = 46.sp))
                HGap(8.dp)
                Txt("kcal eaten", Ty.body, C.muted, Modifier.padding(bottom = 6.dp))
            }
            Gap(8.dp)
            Note("Set your body stats, workouts and goal to get a daily calorie target.")
            Gap(14.dp)
            Btn("Set my targets", { model.foodView = "goal" })
        }
        return
    }
    val left = g.kcal - t.kcal
    val over = left < 0
    val rows = listOf(
        Triple("Calories", t.kcal to g.kcal, if (over) C.red else C.ink) to "kcal",
        Triple("Protein", t.p to g.p, C.protein) to "g",
        Triple("Carbs", t.c to g.c, C.carbs) to "g",
        Triple("Fat", t.f to g.f, C.fat) to "g",
    )
    Block(padding = 18.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(140.dp), contentAlignment = Alignment.Center) {
                Rings(
                    rows.map { (r, _) -> Ring(r.second.first, r.second.second, r.third) },
                    Modifier.size(140.dp),
                    "${jsRound(t.kcal)} of ${g.kcal} kcal, protein ${jsRound(t.p)} of ${g.p} g, carbs ${jsRound(t.c)} of ${g.c} g, fat ${jsRound(t.f)} of ${g.f} g",
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    val n = "${jsRound(abs(left))}"
                    val big = if (n.length >= 4) 16.sp else 20.sp
                    Txt(n, Ty.number.copy(fontSize = big, lineHeight = big * 1.1f), if (over) C.danger else C.ink)
                    Txt(if (over) "over" else "left", Ty.tiny, C.muted)
                }
            }
            HGap(18.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                rows.forEach { (r, unit) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(10.dp).clip(CircleShape).background(r.third))
                        HGap(8.dp)
                        Txt(r.first, Ty.label, C.muted, Modifier.weight(1f), maxLines = 1)
                        Txt("${jsRound(r.second.first)}", Ty.number.copy(fontSize = 15.sp))
                        Txt(" / ${r.second.second}", Ty.tiny, C.muted)
                    }
                }
            }
        }
        Gap(12.dp)
        Note("Goal: ${GOALS.firstOrNull { it.first == model.me.cal.goal }?.second ?: "Maintain"}")
    }
}

@Composable
private fun MealBlock(model: AppModel, key: String, name: String, es: List<FoodEntry>) {
    Block(padding = 0.dp) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 10.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Txt(name, Ty.heading, modifier = Modifier.weight(1f).semantics { heading() })
            if (es.isNotEmpty()) {
                Txt("${jsRound(es.totals().kcal)} kcal", Ty.number.copy(fontSize = 14.sp), C.muted)
                HGap(10.dp)
            }
            Btn("Add", { model.sheet = Sheet.AddFood(key) }, kind = BtnKind.Secondary, small = true, icon = Icons.Plus)
        }
        es.forEach { e ->
            Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(1.dp).background(C.line))
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Txt(e.name, Ty.body, maxLines = 2)
                    Txt("${e.qtyText}, ${jsRound(e.protein)} g protein", Ty.small, C.muted, maxLines = 1)
                }
                Txt("${jsRound(e.kcal)}", Ty.number.copy(fontSize = 15.sp))
                IconBtn(Icons.Close, "Remove ${e.name}", { model.removeFood(e) }, tint = C.muted, size = 40.dp, iconSize = 16.dp)
            }
        }
        if (es.isNotEmpty()) Gap(6.dp)
    }
}

// ---- Targets ----
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Choices(options: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (k, label) -> Chip(label, selected = k == selected, onClick = { onSelect(k) }) }
    }
}

/** A text field that writes to the model as you type. */
@Composable
fun bound(initial: String, onChange: (String) -> Unit): TextFieldState {
    val s = rememberTextFieldState(initial)
    LaunchedEffect(s) {
        var first = true
        snapshotFlow { s.text.toString() }.collect { if (first) first = false else onChange(it) }
    }
    return s
}

@Composable
private fun TargetsView(model: AppModel) {
    val c = model.me.cal
    val age = bound(c.age) { model.setCal(model.me.cal.copy(age = it)) }
    val height = bound(model.me.m["height"].orEmpty()) { model.setMeasure("height", it) }
    val weight = bound(model.me.m["weight"].orEmpty()) { model.setMeasure("weight", it) }

    Heading("About you", top = 0.dp)
    Choices(listOf("f" to "Female", "m" to "Male"), c.sex) { model.setCal(model.me.cal.copy(sex = it)) }
    Gap(12.dp)
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Field(age, Modifier.weight(1f), label = "Age", kind = FieldKind.Number, maxLength = 3, fill = C.surface)
        Field(height, Modifier.weight(1f), label = "Height", kind = FieldKind.Decimal, maxLength = 5, suffix = "cm", fill = C.surface)
        Field(weight, Modifier.weight(1f), label = "Weight", kind = FieldKind.Decimal, maxLength = 5, suffix = "kg", fill = C.surface)
    }
    Heading("Your workouts")
    Choices(WORKOUT_TYPES, c.type) { model.setCal(model.me.cal.copy(type = it)) }
    Gap(12.dp)
    Block {
        Txt("Workouts per week", Ty.bodyStrong)
        Gap(8.dp)
        Stepper(c.days, { model.setCal(model.me.cal.copy(days = it.coerceIn(0, 7))) }, 0, 7, "workouts")
        Gap(14.dp)
        Txt("Outside the gym", Ty.label, C.muted)
        Gap(8.dp)
        Choices(LIFE, c.life) { model.setCal(model.me.cal.copy(life = it)) }
    }
    Heading("Your goal")
    Choices(GOALS, c.goal) { model.setCal(model.me.cal.copy(goal = it)) }
    Gap(16.dp)
    val g = model.targets()
    if (g == null) {
        Note("Add your sex, age, height and weight to see your targets.")
        return
    }
    Block(padding = 20.dp) {
        Row(verticalAlignment = Alignment.Bottom) {
            Txt("${g.kcal}", Ty.display.copy(fontSize = 44.sp, lineHeight = 46.sp))
            HGap(8.dp)
            Txt("kcal per day", Ty.body, C.muted, Modifier.padding(bottom = 6.dp))
        }
        Gap(16.dp)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(Triple("Protein", g.p, C.protein), Triple("Carbs", g.c, C.carbs), Triple("Fat", g.f, C.fat)).forEach { (n, v, col) ->
                Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(C.raised).padding(12.dp)) {
                    Box(Modifier.width(18.dp).height(4.dp).clip(CircleShape).background(col))
                    Gap(8.dp)
                    Txt("$v g", Ty.number.copy(fontSize = 18.sp, lineHeight = 22.sp))
                    Txt(n, Ty.tiny, C.muted)
                }
            }
        }
        Gap(14.dp)
        Note("${GOAL_WHY[c.goal] ?: ""} You burn about ${g.tdee} kcal a day (${g.bmr} at rest).")
    }
    Gap(10.dp)
    Note("This is an estimate, not medical advice. Check your weight weekly and adjust by 100–200 kcal if it isn’t moving the way you want.")
}

// ---- Add food ----
private sealed interface Picked {
    data class FromList(val food: Food) : Picked
    data object Custom : Picked
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun AddFoodSheet(model: AppModel, meal: String, close: () -> Unit) {
    val search = rememberTextFieldState()
    var picked by remember { mutableStateOf<Picked?>(null) }
    var mealKey by remember { mutableStateOf(meal.ifEmpty { mealNow() }) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val detail = remember { BringIntoViewRequester() }
    val q = search.text.toString().trim().lowercase()
    var group by remember { mutableStateOf<String?>(null) }
    val shown = when {
        q.isNotEmpty() -> app.setmate.searchFoods(q)
        group != null -> FOODS.filter { it.cat == group }
        else -> FOODS
    }
    // the whole list (nothing typed, no group chosen) gets a heading per group
    val headings = q.isEmpty() && group == null
    val recent = model.me.fr.mapNotNull { n -> FOODS.firstOrNull { it.n == n } }
    val day = model.foodDay

    // amounts
    val qty = rememberTextFieldState()
    var pieces by remember { mutableStateOf(true) }
    val cName = rememberTextFieldState()
    val cQty = rememberTextFieldState("1")
    val cUnit = rememberTextFieldState("portion")
    val cKcal = rememberTextFieldState()
    val cP = rememberTextFieldState()
    val cC = rememberTextFieldState()
    val cF = rememberTextFieldState()

    fun choose(p: Picked) {
        picked = p
        if (p is Picked.FromList) {
            pieces = p.food.pc != null
            qty.setTextAndPlaceCursorAtEnd(if (p.food.pc != null) "1" else "100")
        }
    }
    LaunchedEffect(picked) { if (picked != null) quietly { detail.bringIntoView() } }

    SheetFrame("Add food", close, tall = true) {
        Field(search, placeholder = "Search foods", kind = FieldKind.Search, leading = Icons.Search, maxLength = 40)
        if (recent.isNotEmpty() && q.isEmpty()) {
            Gap(12.dp)
            Note("Recent")
            Gap(6.dp)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                recent.forEach { f -> Chip(f.n, onClick = { choose(Picked.FromList(f)) }) }
            }
        }
        if (q.isEmpty()) {
            Gap(12.dp)
            Note("Food groups")
            Gap(6.dp)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                app.setmate.FOOD_GROUPS.forEach { g -> Chip(g, selected = g == group, onClick = { group = if (g == group) null else g }) }
            }
        }
        Gap(12.dp)
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(C.raised)) {
            shown.forEachIndexed { i, f ->
                if (headings && (i == 0 || shown[i - 1].cat != f.cat)) {
                    if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(C.line))
                    Txt(f.cat, Ty.label, C.muted, Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 4.dp).semantics { heading() })
                } else if (i > 0) Box(Modifier.fillMaxWidth().padding(horizontal = 14.dp).height(1.dp).background(C.line))
                val on = (picked as? Picked.FromList)?.food == f
                Row(
                    Modifier.fillMaxWidth().defaultMinSize(minHeight = 50.dp).background(if (on) C.ink.copy(alpha = 0.08f) else Color.Transparent)
                        .tap { choose(Picked.FromList(f)) }.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Txt(f.n, Ty.body, modifier = Modifier.weight(1f))
                    HGap(8.dp)
                    Txt("${fmt1(f.kcal)} kcal / 100 ${f.u}", Ty.tiny, C.muted)
                }
            }
            if (shown.isNotEmpty()) Box(Modifier.fillMaxWidth().padding(horizontal = 14.dp).height(1.dp).background(C.line))
            Row(
                Modifier.fillMaxWidth().defaultMinSize(minHeight = 50.dp).tap { choose(Picked.Custom) }.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Plus, size = 18.dp)
                HGap(8.dp)
                Txt(if (shown.isEmpty()) "Nothing found. Add a custom food" else "Not here? Add a custom food", Ty.bodyStrong, modifier = Modifier.weight(1f))
            }
        }
        val p = picked ?: return@SheetFrame
        Column(Modifier.fillMaxWidth().bringIntoViewRequester(detail)) {
            Gap(22.dp)
            when (p) {
                is Picked.FromList -> {
                    val f = p.food
                    Txt(f.n, Ty.title.copy(fontSize = 20.sp))
                    Gap(14.dp)
                    Field(qty, label = "Quantity", kind = FieldKind.Decimal, maxLength = 6, fill = C.raised)
                    Gap(12.dp)
                    Txt("Unit", Ty.label, C.muted, Modifier.padding(start = 2.dp, bottom = 6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (f.pc != null) Chip("${f.pn} (${f.pc} ${f.u})", selected = pieces, onClick = { pieces = true })
                        Chip(if (f.u == "ml") "ml" else "grams", selected = !pieces || f.pc == null, onClick = { pieces = false })
                    }
                    Gap(14.dp)
                    MealChoice(mealKey) { mealKey = it }
                    val portion = portion(f, num(qty.text.toString()), pieces)
                    Gap(16.dp)
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(C.raised).padding(14.dp)) {
                        Txt("${jsRound(portion.kcal)} kcal", Ty.number.copy(fontSize = 18.sp))
                        Txt("${jsRound(portion.protein)} g protein, ${jsRound(portion.carbs)} g carbs, ${jsRound(portion.fat)} g fat", Ty.small, C.muted)
                    }
                    Gap(16.dp)
                    Btn(addLabel(day), {
                        if (portion.qty <= 0) {
                            model.toast("Enter how much you ate")
                            return@Btn
                        }
                        busy = true
                        scope.launch {
                            val e = FoodEntry("", day, mealKey, portion.name, portion.qty, portion.unit, portion.kcal, portion.protein, portion.carbs, portion.fat, 0)
                            if (model.addFood(e, fromList = true)) close()
                            busy = false
                        }
                    }, Modifier.fillMaxWidth(), busy = busy)
                }
                Picked.Custom -> {
                    Txt("Custom food", Ty.title.copy(fontSize = 20.sp))
                    Gap(14.dp)
                    Field(cName, label = "Name", placeholder = "e.g. Homemade lasagne", maxLength = 60)
                    Gap(12.dp)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Field(cQty, Modifier.weight(1f), label = "Amount eaten", kind = FieldKind.Decimal, maxLength = 6)
                        Field(cUnit, Modifier.weight(1f), label = "Unit", maxLength = 12)
                    }
                    Gap(12.dp)
                    Field(cKcal, label = "Calories for that amount", placeholder = "kcal", kind = FieldKind.Decimal, maxLength = 6)
                    Gap(12.dp)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Field(cP, Modifier.weight(1f), label = "Protein g", kind = FieldKind.Decimal, maxLength = 5)
                        Field(cC, Modifier.weight(1f), label = "Carbs g", kind = FieldKind.Decimal, maxLength = 5)
                        Field(cF, Modifier.weight(1f), label = "Fat g", kind = FieldKind.Decimal, maxLength = 5)
                    }
                    Gap(14.dp)
                    MealChoice(mealKey) { mealKey = it }
                    Gap(16.dp)
                    Btn(addLabel(day), {
                        val name = cName.text.toString().trim()
                        val amount = num(cQty.text.toString())
                        val kcalText = cKcal.text.toString().trim()
                        if (name.isEmpty() || amount <= 0 || kcalText.isEmpty()) {
                            model.toast("Add a name, amount and calories")
                            return@Btn
                        }
                        val kcal = num(kcalText)
                        if (kcal > 20000) {
                            model.toast("That’s more calories than one entry can hold")
                            return@Btn
                        }
                        busy = true
                        scope.launch {
                            val e = FoodEntry(
                                "", day, mealKey, name, amount, cUnit.text.toString().trim().ifEmpty { "portion" }, kcal,
                                num(cP.text.toString()), num(cC.text.toString()), num(cF.text.toString()), 0,
                            )
                            if (model.addFood(e, fromList = false)) close()
                            busy = false
                        }
                    }, Modifier.fillMaxWidth(), busy = busy)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MealChoice(selected: String, onSelect: (String) -> Unit) {
    Txt("Meal", Ty.label, C.muted, Modifier.padding(start = 2.dp, bottom = 6.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        MEALS.forEach { (k, n) -> Chip(n, selected = k == selected, onClick = { onSelect(k) }) }
    }
}

/** "Add to today", "Add to yesterday", "Add to Fri 4 Dec" */
private fun addLabel(day: String): String {
    val l = dayLabel(day)
    return "Add to " + if (l == "Today" || l == "Yesterday") l.lowercase() else l
}
