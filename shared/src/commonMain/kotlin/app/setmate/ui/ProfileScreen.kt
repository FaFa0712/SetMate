package app.setmate.ui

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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.setmate.AppModel
import app.setmate.MEASUREMENTS
import app.setmate.QuoteBlock
import app.setmate.Screen
import app.setmate.Sheet
import app.setmate.TERMS
import app.setmate.TERMS_UPDATED
import app.setmate.Tab
import app.setmate.dayLabel
import app.setmate.dayOffset
import app.setmate.explain
import app.setmate.num
import app.setmate.platform.platform
import app.setmate.prText
import app.setmate.row
import app.setmate.shortDate
import app.setmate.suggestExercises
import app.setmate.today
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import androidx.compose.runtime.snapshotFlow

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(model: AppModel, list: LazyListState, padding: PaddingValues) {
    val u = model.user ?: return
    if (model.settingsOpen) {
        SettingsScreen(model, list, padding)
        return
    }
    LaunchedEffect(Unit) { model.loadMine() }
    val expanded = remember { androidx.compose.runtime.mutableStateListOf<String>() }
    // just saved a private workout: open it and scroll to it
    LaunchedEffect(model.justSaved) {
        val id = model.justSaved ?: return@LaunchedEffect
        if (id !in expanded) expanded.add(id)
        // (justSaved is this effect's key: clearing it first would cancel the scroll)
        try {
            // the profile was just opened: wait until its rows are laid out, then scroll
            snapshotFlow { list.layoutInfo.totalItemsCount }.first { it > MINE_ROW }
            list.animateScrollToItem(MINE_ROW)
        } finally {
            if (model.justSaved == id) model.justSaved = null
        }
    }
    val history = model.history()
    val loaded = model.myPosts != null && model.myWorkouts != null
    val me = model.me
    val name = bound(me.name) { model.setName(it) }
    val bio = bound(me.bio) { model.setBio(it) }
    val yrs = bound(me.yrs) { model.setYears(it) }
    val mo = bound(me.mo) { model.setMonths(it) }

    Screen(list, padding) {
        row("head") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(model.author().n, model.author().c, u.id, 64.dp)
                HGap(14.dp)
                Column(Modifier.weight(1f)) {
                    Txt(model.author().n, Ty.title, maxLines = 2)
                    Txt(if (me.name.isBlank()) "Add your name below" else "@${u.username}", Ty.body, C.muted, maxLines = 1)
                }
                IconBtn(Icons.Gear, "Settings", { model.settingsOpen = true }, bg = C.ink.copy(alpha = 0.07f))
            }
            Gap(18.dp)
            Block {
                Field(name, label = "Name", placeholder = "Your name", maxLength = 30, imeAction = ImeAction.Next)
                Gap(12.dp)
                Field(bio, label = "Bio", placeholder = "Add a short bio", maxLength = 90)
            }
            Gap(12.dp)
            QuoteBlock(model, "profile")
        }
        row("time") {
            Heading("Time in the gym")
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Field(yrs, Modifier.weight(1f), label = "Years", kind = FieldKind.Number, maxLength = 2, fill = C.surface)
                Field(mo, Modifier.weight(1f), label = "Months", kind = FieldKind.Number, maxLength = 2, fill = C.surface)
            }
            Gap(8.dp)
            Note(gymSummary(num(model.me.yrs).toInt(), num(model.me.mo).toInt()))
        }
        row("measure") {
            Heading("Measurements")
            MEASUREMENTS.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(bottom = 10.dp)) {
                    pair.forEach { (k, label, unit) ->
                        val s = bound(me.m[k].orEmpty()) { model.setMeasure(k, it) }
                        Field(s, Modifier.weight(1f), label = label, kind = FieldKind.Decimal, maxLength = 5, suffix = unit, fill = C.surface)
                    }
                }
            }
        }
        row("records") {
            Heading("Personal records") { Btn("Add record", { model.sheet = Sheet.NewRecord }, kind = BtnKind.Secondary, small = true, icon = Icons.Plus) }
            if (me.pr.isEmpty()) Note("Add your best lifts, reps and times to track your progress.")
            me.pr.forEachIndexed { i, r ->
                Block(Modifier.padding(bottom = 8.dp), padding = 0.dp) {
                    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).tap(label = "How to do ${r.ex}") { model.sheet = Sheet.Guide(r.ex) }) {
                            Txt(r.ex, Ty.bodyStrong, maxLines = 1)
                            Txt(shortDate(r.d) + (r.prev?.let { ", before ${prText(it.kg, it.reps, it.sec)}" } ?: ""), Ty.small, C.muted, maxLines = 2)
                        }
                        HGap(8.dp)
                        Txt(prText(r.kg, r.reps, r.sec), Ty.number.copy(fontSize = 17.sp))
                        IconBtn(Icons.Close, "Remove ${r.ex} record", { model.removeRecord(i) }, tint = C.muted, size = 40.dp, iconSize = 16.dp)
                    }
                }
            }
        }
        row("progress") {
            Heading("Progress")
            if (!loaded) Note("Loading…") else ProgressList(model, history)
        }
        row("mine") {
            Heading("My workouts") { Btn("Add", { model.sheet = Sheet.NewPost }, kind = BtnKind.Secondary, small = true, icon = Icons.Plus) }
            if (!loaded) Note("Loading…") else MyWorkoutsList(model, history, expanded)
        }
        row("sups") {
            Heading("Supplements")
            if (me.sup.isEmpty()) Note("No supplements added yet.")
            else FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                me.sup.forEachIndexed { i, s -> Chip(s, onRemove = { model.removeSupplement(i) }) }
            }
            Gap(10.dp)
            val add = rememberTextFieldState()
            fun addIt() {
                model.addSupplement(add.text.toString())
                add.clearText()
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Field(add, Modifier.weight(1f), placeholder = "e.g. Creatine, whey protein", maxLength = 40, imeAction = ImeAction.Done, onSubmit = ::addIt, fill = C.surface)
                HGap(8.dp)
                Btn("Add", ::addIt, kind = BtnKind.Secondary)
            }
        }
        row("following") {
            Heading("Following")
            if (me.fol.isEmpty()) Note("You’re not following anyone yet.")
            else FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                me.fol.forEach { n -> Chip("@$n", onRemove = { model.toggleFollow(n) }, removeLabel = "Unfollow $n") }
            }
        }
    }
}

/** The index of row("mine") in the profile list (rows above it: head, time, measure, records, progress). */
private const val MINE_ROW = 5

private fun gymSummary(y: Int, m: Int): String {
    if (y <= 0 && m <= 0) return "Set how long you’ve been training."
    val parts = listOfNotNull(
        if (y > 0) "$y ${if (y == 1) "year" else "years"}" else null,
        if (m > 0) "$m ${if (m == 1) "month" else "months"}" else null,
    )
    return "You’ve been training for ${parts.joinToString(" and ")}."
}

// =====================================================================
// SETTINGS
// =====================================================================
@Composable
private fun SettingsScreen(model: AppModel, list: LazyListState, padding: PaddingValues) {
    val u = model.user ?: return
    Screen(list, padding) {
        row("top") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBtn(Icons.Left, "Back to profile", { model.settingsOpen = false }, bg = C.ink.copy(alpha = 0.07f))
                HGap(12.dp)
                Txt("Settings", Ty.display, modifier = Modifier.semantics { heading() })
            }
        }
        row("account") {
            Heading("Account")
            Group {
                SettingRow("@${u.username}", "Signed in")
                SettingRow("Email", u.email) { model.sheet = Sheet.ChangeEmail }
                SettingRow("Password", "Change your password") { model.sheet = Sheet.ChangePassword }
                SettingRow("Log out", null, last = true) { model.logout() }
            }
        }
        row("look") {
            Heading("Appearance")
            Segmented(listOf("system" to "Auto", "light" to "Light", "dark" to "Dark"), model.themePref, { model.setTheme(it) })
        }
        row("app") {
            Heading("Setmate")
            Group {
                if (platform.canInstall.value) SettingRow("Install Setmate", "Add it to your home screen like a normal app") { platform.install() }
                SettingRow("Support the app", "Share Setmate, send feedback or find buddies") { model.sheet = Sheet.Support }
                SettingRow("Terms and conditions", "How Setmate works and what we do with your data", last = true) { model.sheet = Sheet.Terms }
            }
        }
        row("danger") {
            Heading("Danger zone")
            Group {
                SettingRow("Delete my account", "Removes your account and all your data for good", danger = true, last = true) { model.sheet = Sheet.DeleteAccount }
            }
            Gap(22.dp)
            Txt("Setmate version 2.0", Ty.tiny, C.muted, Modifier.fillMaxWidth(), align = TextAlign.Center)
        }
    }
}

@Composable
private fun Group(content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(C.surface)) { content() }
}

@Composable
private fun SettingRow(title: String, sub: String?, danger: Boolean = false, last: Boolean = false, onClick: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().defaultMinSize(minHeight = 58.dp)
            .then(if (onClick != null) Modifier.tap(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Txt(title, Ty.bodyStrong, if (danger) C.danger else C.ink, maxLines = 1)
            if (sub != null) Txt(sub, Ty.small, C.muted, maxLines = 2)
        }
        if (onClick != null) Icon(Icons.Right, tint = C.faint, size = 18.dp)
    }
    if (!last) Box(Modifier.fillMaxWidth().padding(start = 16.dp).height(1.dp).background(C.line))
}

// =====================================================================
// SHEETS: personal record, email, password, support, terms, delete account
// =====================================================================
@Composable
fun NewRecordSheet(model: AppModel, close: () -> Unit) {
    val ex = rememberTextFieldState()
    val kg = rememberTextFieldState()
    val reps = rememberTextFieldState()
    val sec = rememberTextFieldState()
    var day by remember { mutableStateOf(today()) }
    var picked by remember { mutableStateOf(false) }
    val typed = ex.text.toString().trim()
    val sug = if (picked) emptyList() else suggestExercises(typed, model.exerciseNames()).filter { !it.equals(typed, ignoreCase = true) }
    SheetFrame("Add a personal record", close, tall = true) {
        Field(ex, label = "Exercise", placeholder = "e.g. Bench press", maxLength = 40, imeAction = ImeAction.Next)
        LaunchedEffect(typed) { picked = false }
        if (sug.isNotEmpty()) {
            Gap(6.dp)
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(C.raised)) {
                sug.take(4).forEach { n ->
                    Txt(n, Ty.body, modifier = Modifier.fillMaxWidth().tap {
                        ex.clearText()
                        ex.edit { append(n) }
                        picked = true
                    }.padding(horizontal = 14.dp, vertical = 12.dp))
                }
            }
        }
        Gap(14.dp)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            // moving on to another field means the exercise name is done: hide the suggestions
            Field(kg, Modifier.weight(1f).onFocusChanged { if (it.hasFocus) picked = true }, label = "Weight", kind = FieldKind.Decimal, maxLength = 6, suffix = "kg")
            Field(reps, Modifier.weight(1f).onFocusChanged { if (it.hasFocus) picked = true }, label = "Reps", kind = FieldKind.Number, maxLength = 4)
        }
        Gap(14.dp)
        Field(sec, Modifier.onFocusChanged { if (it.hasFocus) picked = true }, label = "Time in seconds (for holds like a plank)", kind = FieldKind.Number, maxLength = 5, suffix = "s")
        Gap(14.dp)
        Txt("Date", Ty.label, C.muted, Modifier.padding(start = 2.dp, bottom = 6.dp))
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(C.raised), verticalAlignment = Alignment.CenterVertically) {
            IconBtn(Icons.Left, "Day before", { day = dayOffset(day, -1) })
            Txt(dayLabel(day), Ty.bodyStrong, modifier = Modifier.weight(1f), align = TextAlign.Center)
            IconBtn(Icons.Right, "Day after", { day = dayOffset(day, 1) }, enabled = day < today())
        }
        Gap(20.dp)
        Btn("Save record", {
            if (model.saveRecord(ex.text.toString(), num(kg.text.toString()), num(reps.text.toString()).toInt(), num(sec.text.toString()).toInt(), day)) close()
        }, Modifier.fillMaxWidth())
    }
}

@Composable
private fun AccountForm(
    title: String,
    button: String,
    close: () -> Unit,
    danger: Boolean = false,
    fields: @Composable () -> Unit,
    action: suspend () -> Unit,
) {
    var error by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    SheetFrame(title, close) {
        fields()
        ErrorText(error)
        Gap(16.dp)
        Btn(button, {
            busy = true
            error = ""
            scope.launch {
                try {
                    action()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    error = explain(e)
                } finally {
                    busy = false
                }
            }
        }, Modifier.fillMaxWidth(), kind = if (danger) BtnKind.Danger else BtnKind.Primary, busy = busy)
        if (danger) {
            Gap(10.dp)
            Btn("Keep my account", close, Modifier.fillMaxWidth(), kind = BtnKind.Secondary)
        }
    }
}

@Composable
fun ChangeEmailSheet(model: AppModel, close: () -> Unit) {
    val email = rememberTextFieldState()
    val pw = rememberTextFieldState()
    AccountForm("Change email", "Save email", close, fields = {
        Note("Now: ${model.user?.email.orEmpty()}. We’ll send a link to the new address; the change happens when you tap it.")
        Gap(14.dp)
        Field(email, label = "New email", kind = FieldKind.Email, maxLength = 120, imeAction = ImeAction.Next)
        Gap(12.dp)
        Field(pw, label = "Your password", kind = FieldKind.Password, maxLength = 128, imeAction = ImeAction.Done)
    }) {
        model.repo.changeEmail(email.text.toString(), pw.text.toString())
        close()
        model.toast("Check your new inbox and tap the link to confirm the change")
    }
}

@Composable
fun ChangePasswordSheet(model: AppModel, close: () -> Unit) {
    val current = rememberTextFieldState()
    val next = rememberTextFieldState()
    val again = rememberTextFieldState()
    AccountForm("Change password", "Change password", close, fields = {
        Field(current, label = "Current password", kind = FieldKind.Password, maxLength = 128, imeAction = ImeAction.Next)
        Gap(12.dp)
        Field(next, label = "New password", kind = FieldKind.NewPassword, maxLength = 128, imeAction = ImeAction.Next)
        Gap(12.dp)
        Field(again, label = "Repeat new password", kind = FieldKind.NewPassword, maxLength = 128, imeAction = ImeAction.Done)
        Gap(8.dp)
        Note("At least 8 characters. You’ll stay logged in here; other devices will need to log in again.")
    }) {
        if (next.text.toString() != again.text.toString()) throw app.setmate.data.UserError("The new passwords don’t match")
        model.repo.changePassword(current.text.toString(), next.text.toString())
        close()
        model.toast("Password changed")
    }
}

@Composable
fun SupportSheet(model: AppModel, close: () -> Unit) {
    val text = rememberTextFieldState()
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    SheetFrame("Support Setmate", close) {
        Note("Setmate is a small app. These help the most:")
        Gap(12.dp)
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(C.raised)) {
            SettingRow("Share Setmate with a friend", "Training is better with buddies") { model.share() }
            SettingRow("Find your gym buddies", "Add friends, check in together and take on weekly challenges", last = true) {
                close()
                model.budView = app.setmate.BudView.Group
                model.tab = Tab.Buddies
            }
        }
        Gap(18.dp)
        Field(text, label = "Send us feedback", placeholder = "Ideas, bugs, or what you love about Setmate", lines = 4, maxLength = 2000)
        Gap(14.dp)
        Btn("Send feedback", {
            busy = true
            scope.launch {
                if (model.sendFeedback(text.text.toString())) close()
                busy = false
            }
        }, Modifier.fillMaxWidth(), busy = busy)
    }
}

@Composable
fun TermsSheet(close: () -> Unit) {
    SheetFrame("Terms and conditions", close) {
        Note(TERMS_UPDATED)
        TERMS.forEachIndexed { i, (h, t) ->
            Gap(18.dp)
            Txt("${i + 1}. $h", Ty.heading, modifier = Modifier.semantics { heading() })
            Gap(4.dp)
            Txt(t, Ty.body, C.ink)
        }
        Gap(22.dp)
        Btn("Close", close, Modifier.fillMaxWidth(), kind = BtnKind.Secondary)
    }
}

@Composable
fun DeleteAccountSheet(model: AppModel, close: () -> Unit) {
    val pw = rememberTextFieldState()
    AccountForm("Delete your account?", "Delete my account", close, danger = true, fields = {
        Txt("This removes @${model.user?.username.orEmpty()}, your profile, workouts, records, check-ins and food log. It can’t be undone.", Ty.body, C.muted)
        Gap(14.dp)
        Field(pw, label = "Enter your password to confirm", kind = FieldKind.Password, maxLength = 128, imeAction = ImeAction.Done)
    }) {
        if (pw.text.isEmpty()) throw app.setmate.data.UserError("Enter your password")
        model.deleteAccount(pw.text.toString())
        close()
    }
}

