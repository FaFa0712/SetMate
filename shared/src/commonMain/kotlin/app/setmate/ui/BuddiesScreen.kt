package app.setmate.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.rememberTextFieldState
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.setmate.AppModel
import app.setmate.BudView
import app.setmate.MONTHS
import app.setmate.QuoteBlock
import app.setmate.Screen
import app.setmate.Sheet
import app.setmate.challengeFor
import app.setmate.data.Checkin
import app.setmate.data.FeedCheckin
import app.setmate.data.Person
import app.setmate.data.Reply
import app.setmate.daysFromCivil
import app.setmate.isoDay
import app.setmate.longDate
import app.setmate.platform.rememberPhotoPicker
import app.setmate.row
import app.setmate.shortDate
import app.setmate.today
import app.setmate.weekKey
import app.setmate.weekday
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

@Composable
fun BuddiesScreen(model: AppModel, list: LazyListState, padding: PaddingValues) {
    val u = model.user ?: return
    LaunchedEffect(model.budView) { model.refreshBuddies() }
    Screen(list, padding) {
        row("title") {
            Txt("Buddies", Ty.display, modifier = Modifier.semantics { heading() })
            Gap(4.dp)
            Txt("Train together, check in, keep each other going.", Ty.body, C.muted)
            Gap(18.dp)
            if (model.budError.isNotEmpty()) {
                Block(color = C.raised) { Txt(model.budError, Ty.small, C.danger) }
                Gap(12.dp)
            }
        }
        // Requests are always on top, whichever view is open
        if (model.incoming.isNotEmpty()) row("requests") {
            Block(padding = 16.dp) {
                Txt(if (model.incoming.size == 1) "Buddy request" else "${model.incoming.size} buddy requests", Ty.heading, modifier = Modifier.semantics { heading() })
                Gap(4.dp)
                model.incoming.forEach { r -> RequestRow(model, r) }
            }
            Gap(16.dp)
        }
        row("seg") {
            Segmented(
                listOf(BudView.Calendar to "Calendar", BudView.Feed to "Buddy feed", BudView.Group to "Group"),
                model.budView, { model.budView = it },
            )
            Gap(16.dp)
        }
        when (model.budView) {
            BudView.Calendar -> row("cal") { CalendarView(model) }
            BudView.Feed -> {
                val items = model.buddyFeed()
                row("bfnote") { Note("Only you and your buddies can see these."); Gap(12.dp) }
                if (!model.budLoaded) row("bfload") { Placeholder(260.dp) }
                else if (items.isEmpty()) row("bfempty") {
                    val has = model.buddyIds.orEmpty().isNotEmpty()
                    Invite(
                        "Nothing here yet",
                        if (has) "When you or your buddies check in and share the day, it shows up here." else "Add your friends in the Group tab, then check in and share your day.",
                        if (has) "Check in" else "Find friends",
                    ) { model.budView = if (has) BudView.Calendar else BudView.Group }
                }
                items.forEach { item -> row(item.key) { CheckinCard(model, item); Gap(14.dp) } }
            }
            BudView.Group -> row("grp") { GroupView(model, u.id) }
        }
    }
}

@Composable
private fun RequestRow(model: AppModel, r: app.setmate.data.BuddyRequest) {
    val scope = rememberCoroutineScope()
    var busy by remember(r.from) { mutableStateOf(false) }
    PersonLine(r.fromName, "@${r.fromU} wants to be your gym buddy", r.fromC, r.from) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Btn("Accept", {
                busy = true
                scope.launch { model.accept(r.from); busy = false }
            }, small = true, busy = busy)
            IconBtn(Icons.Close, "Decline ${r.fromName}", {
                busy = true
                scope.launch { model.decline(r.from); busy = false }
            }, tint = C.muted, enabled = !busy)
        }
    }
}

// ---- Calendar ----
@Composable
private fun CalendarView(model: AppModel) {
    val month = model.calMonth
    LaunchedEffect(month) { model.ensureMonth(month) }
    val y = month.take(4).toInt()
    val m = month.drop(5).toInt()
    val first = daysFromCivil(y, m, 1)
    val lead = weekday(first)
    val days = (daysFromCivil(if (m == 12) y + 1 else y, if (m == 12) 1 else m + 1, 1) - first).toInt()
    val t = today()
    WeekBlock(model)
    Gap(14.dp)
    Block(padding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBtn(Icons.Left, "Previous month", { model.moveMonth(-1) })
            Txt("${MONTHS[m - 1]} $y", Ty.heading, modifier = Modifier.weight(1f), align = TextAlign.Center)
            IconBtn(Icons.Right, "Next month", { model.moveMonth(1) }, enabled = month < t.take(7))
        }
        Gap(8.dp)
        Row(Modifier.fillMaxWidth()) {
            listOf("M", "T", "W", "T", "F", "S", "S").forEach { Txt(it, Ty.tiny, C.muted, Modifier.weight(1f), align = TextAlign.Center) }
        }
        Gap(6.dp)
        val cells = lead + days
        val rows = (cells + 6) / 7
        for (r in 0 until rows) {
            Row(Modifier.fillMaxWidth()) {
                for (c in 0 until 7) {
                    val i = r * 7 + c - lead
                    Box(Modifier.weight(1f).aspectRatio(1f).padding(3.dp), contentAlignment = Alignment.Center) {
                        if (i in 0 until days) DayCell(model, isoDay(first + i), i + 1, t)
                    }
                }
            }
        }
    }
    Gap(10.dp)
    Note("Tap a day to check in with a gym photo.")
    Gap(14.dp)
    QuoteBlock(model, "buddies", big = true)
}

@Composable
private fun DayCell(model: AppModel, day: String, n: Int, t: String) {
    val ck = model.checkins[day]
    val future = day > t
    val isToday = day == t
    val label = longDate(day) + if (ck != null) ", went to the gym" else ""
    Box(
        Modifier.fillMaxWidth().aspectRatio(1f).clip(CircleShape)
            .background(if (ck != null) C.yellow else androidx.compose.ui.graphics.Color.Transparent)
            .then(if (isToday && ck == null) Modifier.border(2.dp, C.ink, CircleShape) else Modifier)
            .alpha(if (future) 0.35f else 1f)
            .tap(enabled = !future, label = label) { model.sheet = if (ck != null) Sheet.ViewCheckIn(day) else Sheet.CheckIn(day) }
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Txt("$n", if (ck != null || isToday) Ty.number.copy(fontSize = 14.sp) else Ty.label, if (ck != null) C.iron else C.ink)
    }
}

// ---- Buddy feed ----
@Composable
private fun CheckinCard(model: AppModel, item: FeedCheckin) {
    LaunchedEffect(item.key) { model.loadReplies(item) }
    val ck = item.ck
    Block(padding = 0.dp) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 14.dp, top = 14.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Avatar(item.name, item.color, item.owner, 42.dp)
            HGap(12.dp)
            Column(Modifier.weight(1f)) {
                Txt(item.name + if (item.mine) " (you)" else "", Ty.bodyStrong, maxLines = 1)
                Txt(shortDate(ck.day), Ty.small, C.muted)
            }
            GradeBadge(ck.grade)
        }
        DataImage(ck.photo, "Gym photo of ${item.name}", Modifier.fillMaxWidth().padding(horizontal = 12.dp))
        if (ck.text.isNotBlank()) Txt(ck.text, Ty.body, modifier = Modifier.padding(horizontal = 16.dp).padding(top = 12.dp))
        val reps = model.replies[item.key].orEmpty()
        if (reps.isNotEmpty()) {
            Gap(12.dp)
            Column(Modifier.fillMaxWidth().background(C.raised).padding(horizontal = 16.dp, vertical = 12.dp)) { reps.forEach { ReplyLine(it) } }
        }
        if (!item.mine) {
            Row(Modifier.padding(12.dp)) { Btn("Reply", { model.sheet = Sheet.ReplyTo(item) }, kind = BtnKind.Secondary, small = true, icon = Icons.Chat) }
        } else Gap(14.dp)
    }
}

@Composable
private fun ReplyLine(r: Reply) {
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Txt(r.n, Ty.bodyStrong.copy(fontSize = 15.sp), modifier = Modifier.weight(1f, fill = false), maxLines = 1)
            if (r.g > 0) {
                HGap(8.dp)
                Txt("Gym day ${r.g}/10", Ty.tiny, C.bg, Modifier.clip(CircleShape).background(C.ink).padding(horizontal = 8.dp, vertical = 2.dp))
            }
        }
        if (r.t.isNotBlank()) Txt(r.t, Ty.body)
        if (r.photo != null) {
            Gap(6.dp)
            DataImage(r.photo, "Photo in reply from ${r.n}", Modifier.fillMaxWidth(0.7f))
        }
    }
}

// ---- Group: find friends, your buddies, challenges ----
@Composable
private fun GroupView(model: AppModel, myId: String) {
    val query = rememberTextFieldState()
    var results by remember { mutableStateOf<List<Person>?>(null) }
    var searching by remember { mutableStateOf(false) }
    var searchError by remember { mutableStateOf("") }
    LaunchedEffect(query) {
        snapshotFlow { query.text.toString() }.collectLatest { raw ->
            val q = raw.trim().removePrefix("@")
            if (q.length < 2) {
                results = null
                searchError = ""
                return@collectLatest
            }
            delay(300) // search a moment after typing stops
            searching = true
            try {
                results = model.search(raw)
                searchError = ""
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                searchError = app.setmate.explain(e)
            } finally {
                searching = false
            }
        }
    }
    val wk = weekKey()

    Heading("Find your friends", top = 0.dp)
    Field(query, placeholder = "Search by name or @username", kind = FieldKind.Search, leading = Icons.Search, maxLength = 40, fill = C.surface, imeAction = ImeAction.Search)
    if (searchError.isNotEmpty()) ErrorText(searchError)
    val res = results
    if (res != null) {
        Gap(6.dp)
        if (res.isEmpty() && !searching) {
            Note("No one found for “${query.text.toString().trim()}”. Check the spelling, or ask your friend for their username.")
        }
        res.forEach { p -> SearchResult(model, p) }
    } else if (searching) {
        Gap(6.dp)
        Note("Searching…")
    }
    Gap(10.dp)
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(C.ink.copy(alpha = 0.05f)).padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Txt("Your username", Ty.tiny, C.muted)
            Txt("@${model.user?.username.orEmpty()}", Ty.bodyStrong, maxLines = 1)
        }
        Btn("Share", { model.shareUsername() }, kind = BtnKind.Quiet, small = true, icon = Icons.Share)
    }

    Heading("Your group")
    if (!model.budLoaded && model.buddyIds == null) Note("Loading…")
    MemberRow(model, myId, model.author().n, model.author().c, model.myDays(), model.me.chDone == wk, mine = true)
    model.buddies().forEach { b -> MemberRow(model, b.uid, b.name, b.c, model.buddyDays(b.uid), b.chW == wk, mine = false, person = b) }
    if (model.budLoaded && model.buddyIds.orEmpty().isEmpty()) {
        Gap(4.dp)
        Note("Search for your friends above and add them. They become your buddies when they accept.")
    }
    Gap(14.dp)
    Block {
        Txt("Minimum gym days per week", Ty.bodyStrong)
        Gap(8.dp)
        Stepper(model.me.min, { model.setMin(it) }, 1, 7, "days")
        Gap(8.dp)
        Note("Anyone who goes fewer days than this gets the week’s challenge. Only check-ins shared with buddies count for them.")
    }
    if (model.outgoing.isNotEmpty()) {
        Heading("Sent requests")
        val scope = rememberCoroutineScope()
        model.outgoing.forEach { r ->
            PersonLine(r.toName, "Waiting for @${r.toU} to accept", r.toC, r.to) {
                Btn("Cancel", { scope.launch { model.cancelRequest(r.to) } }, kind = BtnKind.Secondary, small = true)
            }
        }
    }
}

@Composable
private fun SearchResult(model: AppModel, p: Person) {
    val scope = rememberCoroutineScope()
    var busy by remember(p.uid) { mutableStateOf(false) }
    PersonLine(p.name, if (p.u.isNotEmpty()) "@${p.u}" else "", p.c, p.uid) {
        when {
            model.isBuddy(p.uid) -> Txt("In your group", Ty.label, C.muted)
            model.gotFrom(p.uid) -> Btn("Accept", { busy = true; scope.launch { model.accept(p.uid); busy = false } }, small = true, busy = busy)
            model.sentTo(p.uid) -> Btn("Requested", { busy = true; scope.launch { model.cancelRequest(p.uid); busy = false } }, kind = BtnKind.Ink, small = true, busy = busy)
            else -> Btn("Add", { busy = true; scope.launch { model.addBuddy(p); busy = false } }, small = true, busy = busy, icon = Icons.Plus)
        }
    }
}

@Composable
private fun MemberRow(model: AppModel, id: String, name: String, color: String, days: Int, done: Boolean, mine: Boolean, person: Person? = null) {
    val min = model.me.min
    val low = days < min
    Block(Modifier.padding(bottom = 10.dp), padding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(name, color, id, 40.dp)
            HGap(12.dp)
            Column(Modifier.weight(1f)) {
                Txt(name + if (mine) " (you)" else "", Ty.bodyStrong, maxLines = 1)
                Txt("$days of $min ${if (min == 1) "day" else "days"}", Ty.small, if (low) C.danger else C.muted)
            }
            if (!mine && person != null) IconBtn(Icons.Close, "Remove $name from your group", { model.sheet = Sheet.RemoveBuddy(person) }, tint = C.muted)
        }
        Gap(8.dp)
        Barbell(days, min, height = 30.dp)
        if (low) {
            Gap(10.dp)
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(if (done) C.green.copy(alpha = if (C.dark) 0.18f else 0.14f) else if (C.dark) C.raised else C.yellow.copy(alpha = 0.22f)).padding(12.dp)) {
                Txt(if (done) "Challenge done" else "This week’s challenge", Ty.label, if (C.dark && !done) C.yellow else C.ink)
                Txt(challengeFor(id), Ty.body)
                if (mine && !done) {
                    Gap(8.dp)
                    Btn("Mark as done", { model.challengeDone() }, kind = BtnKind.Ink, small = true, icon = Icons.Check)
                }
            }
        }
    }
}

// =====================================================================
// SHEETS: check in, view a check-in, reply, remove a buddy
// =====================================================================
@Composable
private fun PhotoField(photo: String?, required: Boolean, onPhoto: (String) -> Unit, onFail: () -> Unit) {
    val picker = rememberPhotoPicker { if (it != null) onPhoto(it) else onFail() }
    Txt(if (required) "Gym photo (required)" else "Photo (optional)", Ty.label, C.muted, Modifier.padding(start = 2.dp, bottom = 6.dp))
    if (photo != null) {
        DataImage(photo, "Chosen photo", Modifier.fillMaxWidth())
        Gap(8.dp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (picker.hasCamera) Btn("Retake", { picker.takePhoto() }, kind = BtnKind.Secondary, small = true, icon = Icons.Camera)
            Btn("Choose another", { picker.pick() }, kind = BtnKind.Secondary, small = true, icon = Icons.Image)
        }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (picker.hasCamera) {
                Btn("Take a photo", { picker.takePhoto() }, Modifier.weight(1f), kind = BtnKind.Secondary, icon = Icons.Camera)
                Btn("Choose", { picker.pick() }, Modifier.weight(1f), kind = BtnKind.Secondary, icon = Icons.Image)
            } else {
                Btn("Take or choose a photo", { picker.pick() }, Modifier.weight(1f), kind = BtnKind.Secondary, icon = Icons.Camera)
            }
        }
    }
}

@Composable
fun CheckInSheet(model: AppModel, day: String, close: () -> Unit) {
    var photo by remember { mutableStateOf<String?>(null) }
    val text = rememberTextFieldState()
    var grade by remember { mutableStateOf(7) }
    var share by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    SheetFrame("Check in, ${shortDate(day)}", close) {
        PhotoField(photo, required = true, onPhoto = { photo = it }, onFail = { model.toast("Couldn’t read that photo") })
        Gap(18.dp)
        Field(text, label = "What did you train?", placeholder = "Exercises, how it felt", lines = 3, maxLength = 300)
        Gap(18.dp)
        GradePicker(grade) { grade = it }
        Gap(10.dp)
        CheckRow(share, { share = it }, "Share with my gym buddies")
        Gap(16.dp)
        Btn("Check in", {
            val p = photo
            if (p == null) {
                model.toast("Add a gym photo to check in")
                return@Btn
            }
            busy = true
            scope.launch {
                if (model.checkIn(Checkin(day, p, text.text.toString().trim(), grade, share))) close()
                busy = false
            }
        }, Modifier.fillMaxWidth(), busy = busy)
    }
}

@Composable
fun ViewCheckInSheet(model: AppModel, day: String, close: () -> Unit) {
    val u = model.user ?: return
    val ck = model.checkins[day]
    if (ck == null) {
        LaunchedEffect(Unit) { close() }
        return
    }
    val item = FeedCheckin(u.id, model.author().n, model.author().c, true, ck)
    LaunchedEffect(day) { if (ck.sh) model.loadReplies(item, force = true) }
    var confirm by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    SheetFrame(shortDate(day), close) {
        DataImage(ck.photo, "Your gym photo", Modifier.fillMaxWidth())
        Gap(14.dp)
        Txt(ck.text.ifBlank { "No workout notes." }, Ty.body, if (ck.text.isBlank()) C.muted else C.ink)
        Gap(12.dp)
        Row(verticalAlignment = Alignment.CenterVertically) {
            GradeBadge(ck.grade)
            HGap(10.dp)
            Note(if (ck.sh) "Shared with your buddies" else "Only you can see this")
        }
        val reps = model.replies[item.key].orEmpty()
        if (reps.isNotEmpty()) {
            Heading("Replies", top = 20.dp)
            reps.forEach { ReplyLine(it) }
        }
        Gap(22.dp)
        Btn(if (confirm) "Remove for good" else "Remove check-in", {
            if (!confirm) {
                confirm = true
                return@Btn
            }
            busy = true
            scope.launch {
                if (model.removeCheckin(day)) close()
                busy = false
            }
        }, Modifier.fillMaxWidth(), kind = if (confirm) BtnKind.Danger else BtnKind.Secondary, busy = busy, icon = Icons.Trash)
    }
}

@Composable
fun ReplySheet(model: AppModel, item: FeedCheckin, close: () -> Unit) {
    val text = rememberTextFieldState()
    var photo by remember { mutableStateOf<String?>(null) }
    var withDay by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val my = model.checkins[item.ck.day]
    SheetFrame("Reply to ${item.name}", close) {
        Field(text, label = "Message", placeholder = "Say something motivating", lines = 3, maxLength = 300)
        Gap(18.dp)
        PhotoField(photo, required = false, onPhoto = { photo = it }, onFail = { model.toast("Couldn’t read that photo") })
        Gap(12.dp)
        CheckRow(
            withDay, { withDay = it },
            "Reply with my gym day" + if (my == null) " (check in for ${shortDate(item.ck.day)} first)" else "",
            enabled = my != null,
        )
        Gap(16.dp)
        Btn("Send reply", {
            busy = true
            scope.launch {
                if (model.sendReply(item, text.text.toString(), photo, withDay && my != null)) close()
                busy = false
            }
        }, Modifier.fillMaxWidth(), busy = busy)
    }
}

@Composable
fun RemoveBuddySheet(model: AppModel, p: Person, close: () -> Unit) {
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    SheetFrame("Remove ${p.name}?", close) {
        Txt("You’ll stop seeing each other’s shared check-ins. You can add each other again later.", Ty.body, C.muted)
        Gap(20.dp)
        Btn("Remove buddy", {
            busy = true
            scope.launch {
                if (model.removeBuddy(p.uid)) close()
                busy = false
            }
        }, Modifier.fillMaxWidth(), kind = BtnKind.Danger, busy = busy)
        Gap(10.dp)
        Btn("Keep", close, Modifier.fillMaxWidth(), kind = BtnKind.Secondary)
    }
}
