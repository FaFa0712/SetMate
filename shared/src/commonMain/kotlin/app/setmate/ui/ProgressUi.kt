package app.setmate.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.setmate.AppModel
import app.setmate.Change
import app.setmate.ExerciseProgress
import app.setmate.Logged
import app.setmate.Measure
import app.setmate.Sheet
import app.setmate.changesFor
import app.setmate.exerciseKey
import app.setmate.fmt1
import app.setmate.isoDay
import app.setmate.localEpochDay
import app.setmate.parseLift
import app.setmate.progressOf
import app.setmate.shortDate
import app.setmate.since
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt

// Progress: every exercise you've logged, compared with the last time you did it.
// One series per chart (no legend: the title names it), a 2 dp line, 8 dp dots with
// a surface ring, hairline grid, and the values in text beside it and in the table.

/** "+2.5 kg" with an arrow: green when better, grey when less or the same. */
@Composable
fun ChangeTag(c: Change?, modifier: Modifier = Modifier, short: Boolean = false) {
    if (c == null) {
        Txt("First log", Ty.tiny, C.muted, modifier, maxLines = 1)
        return
    }
    val color = if (c.dir > 0) C.good else C.muted
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        if (c.dir != 0) {
            Icon(if (c.dir > 0) Icons.Up else Icons.Down, tint = color, size = 13.dp)
            HGap(3.dp)
        }
        Txt(if (short && c.dir == 0) "Same" else c.text, Ty.tiny.copy(fontWeight = FontWeight.SemiBold), color, maxLines = 1)
    }
}

/** A value in its measure: "72.5 kg", "12 reps", "45 s". */
fun valueText(v: Double, m: Measure): String = when (m) {
    Measure.Kg -> "${fmt1(v)} kg"
    Measure.Reps -> "${fmt1(v)} ${if (v == 1.0) "rep" else "reps"}"
    Measure.Seconds -> "${fmt1(v)} s"
}

private fun dayOf(at: Long) = shortDate(isoDay(localEpochDay(at)))

/** A small line of an exercise's sessions, ending in a dot. */
@Composable
fun Sparkline(values: List<Double>, modifier: Modifier = Modifier) {
    val line = C.accent
    val ring = C.surface
    Canvas(modifier.clearAndSetSemantics {}) {
        if (values.size < 2) return@Canvas
        val pad = 7.dp.toPx()
        val lo = values.min()
        val hi = values.max()
        fun x(i: Int) = pad + i * (size.width - 2 * pad) / (values.size - 1)
        fun y(v: Double) = if (hi == lo) size.height / 2 else size.height - pad - ((v - lo) / (hi - lo) * (size.height - 2 * pad)).toFloat()
        val path = Path()
        values.forEachIndexed { i, v -> if (i == 0) path.moveTo(x(i), y(v)) else path.lineTo(x(i), y(v)) }
        drawPath(path, line, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        val end = Offset(x(values.lastIndex), y(values.last()))
        drawCircle(ring, 6.dp.toPx(), end)
        drawCircle(line, 4.dp.toPx(), end)
    }
}

/** Clean steps for the value axis: 1, 2, 2.5 or 5 times a power of ten. */
private fun niceStep(span: Double): Double {
    if (span <= 0) return 1.0
    val raw = span / 3
    val p = 10.0.pow(floor(log10(raw)))
    return listOf(1.0, 2.0, 2.5, 5.0, 10.0).map { it * p }.first { it >= raw }
}

/** The big chart in an exercise's sheet. Tap or drag along it to read a session. */
@Composable
fun ProgressChart(p: ExerciseProgress, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val values = p.sessions.map { p.value(it) }
    val line = C.accent
    val wash = C.accent.copy(alpha = 0.10f)
    val grid = C.line
    val ring = C.surface
    val cross = C.muted
    val measurer = rememberTextMeasurer()
    val label = Ty.tiny.copy(color = C.muted)
    val lo0 = values.min()
    val hi0 = values.max()
    val step = niceStep(if (hi0 > lo0) hi0 - lo0 else max(1.0, hi0 * 0.1))
    var lo = floor(lo0 / step) * step
    var hi = ceil(hi0 / step) * step
    if (hi - lo < step) { lo -= step; hi += step }
    if (lo < 0 && lo0 >= 0) lo = 0.0
    val ticks = generateSequence(lo) { it + step }.takeWhile { it <= hi + step / 1000 }.toList()
    val description = "${p.name}: ${valueText(values.first(), p.measure)} on ${dayOf(p.sessions.first().at)}, " +
        "${valueText(values.last(), p.measure)} on ${dayOf(p.sessions.last().at)}, over ${values.size} workouts"
    val left = 44.dp
    val right = 14.dp
    Canvas(
        modifier.fillMaxWidth().height(210.dp)
            .pointerInput(values.size) {
                val l = left.toPx()
                val r = right.toPx()
                fun nearest(px: Float): Int {
                    if (values.size < 2) return 0
                    val t = ((px - l) / (size.width - l - r)).coerceIn(0f, 1f)
                    return (t * (values.size - 1)).roundToInt()
                }
                detectTapGestures { onSelect(nearest(it.x)) }
            }
            .pointerInput(values.size) {
                val l = left.toPx()
                val r = right.toPx()
                detectHorizontalDragGestures { change, _ ->
                    if (values.size >= 2) {
                        val t = ((change.position.x - l) / (size.width - l - r)).coerceIn(0f, 1f)
                        onSelect((t * (values.size - 1)).roundToInt())
                    }
                }
            }
            .semantics { contentDescription = description },
    ) {
        val l = left.toPx()
        val r = right.toPx()
        val top = 10.dp.toPx()
        val bottom = size.height - 26.dp.toPx()
        fun x(i: Int) = if (values.size < 2) (l + size.width - r) / 2 else l + i * (size.width - l - r) / (values.size - 1)
        fun y(v: Double) = (bottom - (v - lo) / (hi - lo) * (bottom - top)).toFloat()
        // value axis: hairlines with clean numbers
        ticks.forEach { t ->
            val yy = y(t)
            drawLine(grid, Offset(l, yy), Offset(size.width - r, yy), 1.dp.toPx())
            val text = measurer.measure(fmt1(t), label)
            drawText(text, topLeft = Offset(l - 8.dp.toPx() - text.size.width, yy - text.size.height / 2))
        }
        // first and last day underneath
        val first = measurer.measure(dayOf(p.sessions.first().at), label)
        drawText(first, topLeft = Offset((x(0) - first.size.width / 2).coerceAtLeast(0f), bottom + 8.dp.toPx()))
        if (values.size > 1) {
            val last = measurer.measure(dayOf(p.sessions.last().at), label)
            drawText(last, topLeft = Offset((x(values.lastIndex) - last.size.width / 2).coerceAtMost(size.width - last.size.width), bottom + 8.dp.toPx()))
        }
        if (values.size > 1) {
            val path = Path()
            values.forEachIndexed { i, v -> if (i == 0) path.moveTo(x(i), y(v)) else path.lineTo(x(i), y(v)) }
            val area = Path().apply {
                addPath(path)
                lineTo(x(values.lastIndex), bottom)
                lineTo(x(0), bottom)
                close()
            }
            drawPath(area, wash)
            drawPath(path, line, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        val sel = selected.coerceIn(0, values.lastIndex)
        drawLine(cross, Offset(x(sel), top), Offset(x(sel), bottom), 1.dp.toPx())
        values.forEachIndexed { i, v ->
            if (values.size <= 16 || i == sel || i == values.lastIndex) {
                val c = Offset(x(i), y(v))
                drawCircle(ring, (if (i == sel) 8 else 6).dp.toPx(), c)
                drawCircle(line, (if (i == sel) 6 else 4).dp.toPx(), c)
            }
        }
    }
}

/** Progress in the profile: each exercise's latest log, the change since last time and a small line. */
@Composable
fun ProgressList(model: AppModel, history: List<Logged>) {
    val all = remember(history) { progressOf(history) }
    var showAll by remember { mutableStateOf(false) }
    if (all.isEmpty()) {
        Note("Log workouts with weights or reps, public or private, and each exercise’s progress shows up here.")
        return
    }
    val shown = if (showAll) all else all.take(5)
    Block(padding = 0.dp) {
        shown.forEachIndexed { i, p ->
            if (i > 0) Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(1.dp).background(C.line))
            val latest = p.latest
            Row(
                Modifier.fillMaxWidth().defaultMinSize(minHeight = 64.dp)
                    .tap(label = "${p.name} progress") { model.sheet = Sheet.Progress(exerciseKey(p.name)) }
                    .padding(start = 16.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Txt(p.name, Ty.bodyStrong, maxLines = 1)
                    Txt(latest.lift.detail.ifEmpty { valueText(p.value(latest), p.measure) }, Ty.small, C.muted, maxLines = 1)
                }
                if (p.sessions.size >= 2) {
                    HGap(8.dp)
                    Sparkline(p.sessions.map { p.value(it) }, Modifier.width(64.dp).height(34.dp))
                }
                HGap(10.dp)
                ChangeTag(p.change, Modifier.width(74.dp), short = true)
                Icon(Icons.Right, tint = C.faint, size = 16.dp)
            }
        }
    }
    if (all.size > 5) {
        Gap(6.dp)
        Btn(if (showAll) "Show fewer" else "Show all ${all.size} exercises", { showAll = !showAll }, kind = BtnKind.Quiet, small = true)
    }
}

/** One of your workouts in the profile, shared or private. */
private class Mine(val id: String, val title: String, val at: Long, val ex: List<String>, val private: Boolean, val cc: Int, val pending: Boolean)

/** Your workouts, newest first. Tap one to see what changed since the last time. */
@Composable
fun MyWorkoutsList(model: AppModel, history: List<Logged>, expanded: MutableList<String>) {
    val mine = remember(model.myPosts, model.myWorkouts) {
        (model.myPosts.orEmpty().map { Mine(it.id, it.title, it.at, it.ex, false, it.cc, it.pending) } +
            model.myWorkouts.orEmpty().map { Mine(it.id, it.title, it.at, it.ex, true, 0, it.pending) })
            .sortedByDescending { it.at }
    }
    var showAll by remember { mutableStateOf(false) }
    if (mine.isEmpty()) {
        Note("Workouts you add show up here: public ones are in everyone’s feed too, private ones only here.")
        return
    }
    val shown = if (showAll) mine else mine.take(8)
    shown.forEach { w ->
        val open = w.id in expanded
        Block(Modifier.padding(bottom = 8.dp), padding = 0.dp) {
            Row(
                Modifier.fillMaxWidth().tap(label = if (open) "Hide ${w.title}" else "Show ${w.title}") { if (open) expanded.remove(w.id) else expanded.add(w.id) }
                    .semantics { selected = open }
                    .padding(start = 16.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Txt(w.title, Ty.bodyStrong, maxLines = 1)
                    Gap(2.dp)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (w.private) Icons.Lock else Icons.Public, tint = C.muted, size = 14.dp)
                        HGap(5.dp)
                        val parts = listOfNotNull(
                            if (w.private) "Only you" else "Public",
                            if (w.pending) "waiting to sync" else since(w.at),
                            count(w.ex.size, "exercise"),
                            if (!w.private && w.cc > 0) count(w.cc, "comment") else null,
                        )
                        Txt(parts.joinToString(", "), Ty.small, C.muted, maxLines = 1)
                    }
                }
                Icon(Icons.Expand, Modifier.rotate(if (open) 180f else 0f), tint = C.faint, size = 18.dp)
                IconBtn(Icons.Trash, "Delete ${w.title}", { model.sheet = if (w.private) Sheet.DeleteWorkout(w.id) else Sheet.DeletePost(w.id) }, tint = C.muted)
            }
            if (open) {
                val changes = remember(w.id, history) { changesFor(Logged(w.id, w.title, w.at, w.ex, w.private), history) }
                Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp)) {
                    w.ex.forEach { line ->
                        val lift = parseLift(line)
                        val c = changes[exerciseKey(lift.name)]
                        Box(Modifier.fillMaxWidth().height(1.dp).background(C.line))
                        Row(Modifier.fillMaxWidth().padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Txt(lift.name, Ty.body, maxLines = 2)
                                if (lift.detail.isNotEmpty()) Txt(lift.detail, Ty.number.copy(fontSize = 13.sp, lineHeight = 18.sp), C.muted)
                            }
                            HGap(10.dp)
                            Column(horizontalAlignment = Alignment.End) {
                                ChangeTag(c?.first)
                                if (c != null) Txt("vs ${dayOf(c.second.at)}", Ty.tiny, C.faint, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }
    if (mine.size > 8) {
        Btn(if (showAll) "Show fewer" else "Show all ${mine.size} workouts", { showAll = !showAll }, kind = BtnKind.Quiet, small = true)
    }
}

/** An exercise's whole story: the chart, the change since the first log and every session. */
@Composable
fun ProgressSheet(model: AppModel, key: String, close: () -> Unit) {
    val history = model.history()
    val p = remember(history, key) { progressOf(history).firstOrNull { exerciseKey(it.name) == key } }
    if (p == null) {
        SheetFrame("Progress", close) {
            Note("No logs for this exercise yet.")
            Gap(16.dp)
            Btn("Done", close, Modifier.fillMaxWidth(), kind = BtnKind.Secondary)
        }
        return
    }
    var sel by remember(p.sessions.size) { mutableStateOf(p.sessions.lastIndex) }
    val s = p.sessions[sel.coerceIn(0, p.sessions.lastIndex)]
    SheetFrame(p.name, close, tall = true) {
        Row(verticalAlignment = Alignment.Bottom) {
            Txt(fmt1(p.value(p.latest)), Ty.display.copy(fontSize = 40.sp, lineHeight = 44.sp))
            HGap(6.dp)
            Txt(p.measure.unit, Ty.bodyStrong, C.muted, Modifier.padding(bottom = 5.dp))
        }
        val total = p.total
        Txt(
            when {
                p.sessions.size < 2 -> "Your first log, ${dayOf(p.latest.at)}. Log it again to see your progress."
                abs(total) < 0.05 -> "Same as your first log on ${dayOf(p.sessions.first().at)}"
                else -> (if (total > 0) "+" else "−") + valueText(abs(total), p.measure) + " since your first log on ${dayOf(p.sessions.first().at)}"
            },
            Ty.small.copy(fontWeight = FontWeight.SemiBold),
            if (total > 0.05) C.good else C.muted,
        )
        Gap(18.dp)
        // the session the chart points at
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(C.raised).padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Txt(dayOf(s.at), Ty.label, C.muted)
            HGap(10.dp)
            Txt(s.lift.detail.ifEmpty { valueText(p.value(s), p.measure) }, Ty.bodyStrong, modifier = Modifier.weight(1f), maxLines = 1)
            Txt(s.title, Ty.small, C.muted, maxLines = 1, modifier = Modifier.weight(1f, fill = false))
        }
        Gap(10.dp)
        ProgressChart(p, sel, { sel = it })
        Heading("Every workout", top = 20.dp)
        val logged = history.associateBy { it.id }
        Block(padding = 0.dp, color = C.raised) {
            p.sessions.indices.reversed().forEachIndexed { n, i ->
                val ss = p.sessions[i]
                val prev = p.sessions.getOrNull(i - 1)
                if (n > 0) Box(Modifier.fillMaxWidth().padding(horizontal = 14.dp).height(1.dp).background(C.line))
                Row(
                    Modifier.fillMaxWidth().tap(label = "Show ${dayOf(ss.at)} on the chart") { sel = i }
                        .background(if (i == sel) C.ink.copy(alpha = 0.06f) else androidx.compose.ui.graphics.Color.Transparent)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (logged[ss.workoutId]?.private == true) {
                                Icon(Icons.Lock, tint = C.muted, size = 13.dp)
                                HGap(4.dp)
                            }
                            Txt("${dayOf(ss.at)}, ${ss.title}", Ty.small, C.muted, maxLines = 1)
                        }
                        Txt(ss.lift.detail.ifEmpty { valueText(p.value(ss), p.measure) }, Ty.bodyStrong, maxLines = 1)
                    }
                    HGap(8.dp)
                    ChangeTag(prev?.let { app.setmate.compareLifts(ss.lift, it.lift) })
                }
            }
        }
        // only where there's a real guide: a run or a custom exercise gets no generic gym tips
        if (app.setmate.guideFor(p.name) != null) {
            Gap(16.dp)
            Btn("How to do ${p.name.lowercase()}", { model.sheet = Sheet.Guide(p.name) }, Modifier.fillMaxWidth(), kind = BtnKind.Secondary)
        }
    }
}

@Composable
fun DeleteWorkoutSheet(model: AppModel, id: String, close: () -> Unit) {
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    SheetFrame("Delete this workout?", close) {
        Txt("It’s removed from your profile and your progress. Nobody else could see it.", Ty.body, C.muted)
        Gap(20.dp)
        Btn("Delete workout", {
            busy = true
            scope.launch {
                if (model.deleteWorkout(id)) close()
                busy = false
            }
        }, Modifier.fillMaxWidth(), kind = BtnKind.Danger, busy = busy)
        Gap(10.dp)
        Btn("Keep it", close, Modifier.fillMaxWidth(), kind = BtnKind.Secondary)
    }
}

/** "1 exercise", "3 exercises" */
internal fun count(n: Int, word: String) = "$n $word" + if (n == 1) "" else "s"

