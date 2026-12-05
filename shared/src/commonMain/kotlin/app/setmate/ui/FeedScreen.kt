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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.setmate.AppModel
import app.setmate.BudView
import app.setmate.QuoteBlock
import app.setmate.Reaction
import app.setmate.Screen
import app.setmate.Sheet
import app.setmate.Tab
import app.setmate.cleanExercise
import app.setmate.data.Post
import app.setmate.exerciseParts
import app.setmate.greeting
import app.setmate.longDate
import app.setmate.row
import app.setmate.since
import app.setmate.today
import app.setmate.workoutMinutes
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FeedScreen(model: AppModel, list: LazyListState, padding: PaddingValues) {
    val u = model.user ?: return
    val search = rememberTextFieldState(model.feedQuery)
    LaunchedEffect(search) { snapshotFlow { search.text.toString() }.collect { model.feedQuery = it } }
    LaunchedEffect(Unit) { model.refreshFeedIfStale() }
    val q = model.feedQuery.trim().lowercase()

    Screen(list, padding) {
        if (q.isEmpty()) {
            row("hello") {
                Txt(longDate(today()), Ty.label, C.muted)
                Gap(6.dp)
                Txt("${greeting()},", Ty.display, modifier = Modifier.semantics { heading() })
                // first name only ("Ioana", not "Ioana Dumitrescu"); @username when there's no name
                val first = model.me.name.trim().substringBefore(' ')
                Txt(first.ifEmpty { model.author().n }, Ty.display, C.ink, maxLines = 2)
                Gap(20.dp)
                WeekBlock(model) {
                    model.budView = BudView.Calendar
                    model.tab = Tab.Buddies
                }
                Gap(12.dp)
                QuoteBlock(model, "hero", big = true)
                Gap(20.dp)
            }
        }
        row("search") {
            Field(search, placeholder = "Search workouts, exercises or people", kind = FieldKind.Search, leading = Icons.Search, maxLength = 60, fill = C.surface, imeAction = ImeAction.Search)
            if (q.isEmpty()) {
                Gap(12.dp)
                Segmented(listOf("all" to "Everyone", "fol" to "Following"), model.feedFilter, { model.feedFilter = it })
            }
            Gap(16.dp)
        }
        if (q.isNotEmpty()) {
            val people = model.posts.filter { it.uid != u.id }.associateBy { it.author.u }.values
                .filter { (it.author.n + " " + it.author.u).lowercase().contains(q) }
            val exercises = model.exerciseNames().filter { it.lowercase().contains(q) }
            val workouts = model.posts.filter { p -> (listOf(p.title, p.good) + p.ex).joinToString(" ").lowercase().contains(q) }
            if (people.isEmpty() && exercises.isEmpty() && workouts.isEmpty()) {
                row("none") { Note("Nothing found for “${model.feedQuery.trim()}”. Try an exercise like squat or a person’s name.") }
            }
            if (people.isNotEmpty()) row("people") {
                Heading("People", top = 4.dp)
                people.forEach { p ->
                    PersonLine(p.author.n, "@${p.author.u}", p.author.c, p.uid) { FollowButton(model, p.author.u) }
                }
            }
            if (exercises.isNotEmpty()) row("exercises") {
                Heading("Exercises")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    exercises.forEach { x -> Chip(x, onClick = { model.sheet = Sheet.Guide(x) }) }
                }
            }
            if (workouts.isNotEmpty()) {
                row("wh") { Heading("Workouts") }
                workouts.forEach { p -> row("w-${p.id}") { PostCard(model, p); Gap(14.dp) } }
            }
            return@Screen
        }

        val shown = if (model.feedFilter == "fol") model.posts.filter { it.uid == u.id || model.isFollowing(it.author.u) } else model.posts
        when {
            model.feedLoadedAt == 0L -> row("loading") {
                Placeholder(); Gap(14.dp); Placeholder()
            }
            shown.isEmpty() && model.feedFilter == "fol" -> row("empty") {
                Note("Follow people to see their workouts here. Tap Follow on a post, or search for a name.")
            }
            shown.isEmpty() -> row("empty") {
                Invite("No workouts yet", "Be the first to share a session with everyone on Setmate.", "Post a workout") { model.sheet = Sheet.NewPost }
            }
        }
        shown.forEachIndexed { i, p ->
            row(p.id) {
                PostCard(model, p)
                Gap(14.dp)
                if (i % 3 == 1 && i < shown.size - 1) {
                    QuoteBlock(model, "feed$i")
                    Gap(14.dp)
                }
            }
        }
        if (model.feedMore && model.feedFilter == "all") row("more") {
            val scope = rememberCoroutineScope()
            Btn(if (model.feedBusy) "Loading…" else "Load more workouts", { scope.launch { model.loadFeed(more = true) } }, Modifier.fillMaxWidth(), kind = BtnKind.Secondary, busy = model.feedBusy)
        }
    }
}

/** This week at a glance: gym days in the last 7 days on the barbell. */
@Composable
fun WeekBlock(model: AppModel, onOpen: (() -> Unit)? = null) {
    val days = model.myDays()
    val min = model.me.min
    Block(padding = 18.dp) {
        Row(verticalAlignment = Alignment.Bottom) {
            Txt("$days", Ty.display.copy(fontSize = 44.sp, lineHeight = 44.sp))
            HGap(8.dp)
            Column(Modifier.weight(1f).padding(bottom = 4.dp)) {
                Txt("of $min gym ${if (min == 1) "day" else "days"}", Ty.bodyStrong)
                Txt("in the last 7 days", Ty.small, C.muted)
            }
            if (onOpen != null) Btn("Check in", onOpen, kind = BtnKind.Secondary, small = true, icon = Icons.Calendar)
        }
        Gap(14.dp)
        Barbell(days, min, height = 60.dp)
        if (days < min) {
            Gap(10.dp)
            Note(if (min - days == 1) "One more day to reach your weekly minimum." else "${min - days} more days to reach your weekly minimum.")
        } else {
            Gap(10.dp)
            Note("Weekly minimum reached. Strong week.")
        }
    }
}

@Composable
fun PersonLine(name: String, sub: String, stored: String, seed: String, trailing: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Avatar(name, stored, seed, 42.dp)
        HGap(12.dp)
        Column(Modifier.weight(1f)) {
            Txt(name, Ty.bodyStrong, maxLines = 1)
            // people without a name show as @username: don't repeat it underneath
            val line = when {
                sub == name -> ""
                sub.startsWith("$name ") -> sub.removePrefix("$name ").replaceFirstChar { it.uppercase() }
                else -> sub
            }
            if (line.isNotEmpty()) Txt(line, Ty.small, C.muted, maxLines = 2)
        }
        HGap(8.dp)
        trailing()
    }
}

@Composable
fun FollowButton(model: AppModel, username: String) {
    val on = model.isFollowing(username)
    Btn(if (on) "Following" else "Follow", { model.toggleFollow(username) }, kind = if (on) BtnKind.Ink else BtnKind.Secondary, small = true)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PostCard(model: AppModel, p: Post) {
    val u = model.user ?: return
    val own = p.uid == u.id
    val scope = rememberCoroutineScope()
    Block(padding = 0.dp) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 10.dp, top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Avatar(p.author.n, p.author.c, p.uid, 42.dp)
            HGap(12.dp)
            Column(Modifier.weight(1f)) {
                Txt(p.author.n, Ty.bodyStrong, maxLines = 1)
                Txt(if (p.pending) "Waiting to sync" else since(p.at), Ty.small, C.muted, maxLines = 1)
            }
            if (own) IconBtn(Icons.Trash, "Delete this workout", { model.sheet = Sheet.DeletePost(p.id) }, tint = C.muted)
            else FollowButton(model, p.author.u)
        }
        Column(Modifier.padding(horizontal = 16.dp)) {
            Gap(12.dp)
            Txt(p.title, Ty.title.copy(fontSize = 21.sp, lineHeight = 27.sp))
            Gap(6.dp)
            Txt("${p.ex.size} ${if (p.ex.size == 1) "exercise" else "exercises"}, about ${workoutMinutes(p.ex)} min", Ty.small, C.muted)
            Gap(10.dp)
        }
        // the exercises, in order: tap one for its animation and form tips
        p.ex.forEachIndexed { i, x ->
            val (name, sets) = exerciseParts(x)
            Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(1.dp).background(C.line))
            Row(
                Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).tap(label = "How to do $name") { model.sheet = Sheet.Guide(x) }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Txt((i + 1).toString().padStart(2, '0'), Ty.number.copy(fontSize = 13.sp), C.faint, Modifier.width(30.dp))
                Txt(name, Ty.body, C.ink, Modifier.weight(1f), maxLines = 2)
                if (sets.isNotEmpty()) {
                    HGap(8.dp)
                    Txt(sets, Ty.number.copy(fontSize = 14.sp), C.muted)
                }
                if (model.mediaUrl(cleanExercise(x)) != null) {
                    HGap(10.dp)
                    Icon(Icons.Play, tint = C.muted, size = 14.dp)
                }
                HGap(6.dp)
                Icon(Icons.Right, tint = C.faint, size = 16.dp)
            }
        }
        Column(Modifier.padding(horizontal = 16.dp)) {
            Box(Modifier.fillMaxWidth().height(1.dp).background(C.line))
            Gap(12.dp)
            Txt("Good for", Ty.label, C.muted)
            Txt(p.good, Ty.body)
            if (p.avoid.isNotEmpty()) {
                Gap(12.dp)
                Txt("Go easy with", Ty.label, C.muted)
                Gap(6.dp)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    p.avoid.forEach { a -> Chip(a) }
                }
            }
            Gap(12.dp)
        }
        // reactions, comments, send yours
        // "Send yours" moves to its own line when the counts get long on a narrow phone
        FlowRow(
            Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val mine = p.mine(u.id)
                Reaction.entries.forEach { r ->
                    val icon = when (r) { Reaction.Strong -> Icons.Strong; Reaction.Fire -> Icons.Fire; Reaction.Respect -> Icons.Star }
                    CountButton(icon, p.count(r.emoji), r.emoji in mine, "${r.label}, ${p.count(r.emoji)}") { model.react(p, r.emoji) }
                }
                CountButton(Icons.Chat, p.cc, p.id in model.openThreads, "Comments, ${p.cc}") { model.toggleThread(p.id) }
            }
            if (!own) Btn("Send yours", { model.sheet = Sheet.SendWorkout(p) }, kind = BtnKind.Quiet, small = true, icon = Icons.Send)
        }
        if (p.id in model.openThreads) {
            Column(Modifier.fillMaxWidth().background(C.raised).padding(16.dp)) {
                val list = model.comments[p.id]
                when {
                    list == null -> { Note("Loading comments…"); Gap(10.dp) }
                    list.isEmpty() -> { Note("No comments yet. Say something nice."); Gap(10.dp) }
                    else -> list.forEach { c ->
                        Column(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Txt(c.n, Ty.bodyStrong.copy(fontSize = 15.sp), maxLines = 1, modifier = Modifier.weight(1f, fill = false))
                                HGap(8.dp)
                                Txt(if (c.pending) "Waiting to sync" else since(c.at), Ty.tiny, C.muted)
                            }
                            if (c.k) {
                                Gap(4.dp)
                                Txt("Sent a workout", Ty.tiny, C.onAccent, Modifier.clip(CircleShape).background(C.accent).padding(horizontal = 8.dp, vertical = 2.dp))
                            }
                            Gap(2.dp)
                            Txt(c.t, Ty.body)
                        }
                    }
                }
                val text = rememberTextFieldState()
                var sending by remember { mutableStateOf(false) }
                fun send() {
                    val v = text.text.toString()
                    if (v.isBlank() || sending) return
                    sending = true
                    scope.launch {
                        if (model.addComment(p, v)) text.clearText()
                        sending = false
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Field(text, Modifier.weight(1f), placeholder = "Add a comment", maxLength = 300, imeAction = ImeAction.Send, onSubmit = ::send, fill = C.surface)
                    HGap(8.dp)
                    Btn("Send", ::send, busy = sending)
                }
            }
        }
    }
}

@Composable
private fun CountButton(icon: androidx.compose.ui.graphics.vector.ImageVector, count: Int, on: Boolean, label: String, onClick: () -> Unit) {
    Row(
        Modifier.defaultMinSize(minHeight = 40.dp).clip(CircleShape).background(if (on) C.ink else Color.Transparent)
            .tap(label = label, onClick = onClick).semantics { contentDescription = label; selected = on }
            .defaultMinSize(minWidth = 40.dp).padding(horizontal = if (count > 0) 9.dp else 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(icon, tint = if (on) C.bg else C.muted, size = 20.dp)
        // no "0" next to every icon: a count shows once there is one
        if (count > 0) {
            HGap(5.dp)
            Txt("$count", Ty.number.copy(fontSize = 14.sp), if (on) C.bg else C.muted)
        }
    }
}

// =====================================================================
// SHEETS: post a workout, send yours, delete, exercise guide
// =====================================================================
private class ExDraft(val name: String, val sets: TextFieldState, val reps: TextFieldState, val kg: TextFieldState, val last: app.setmate.Lift?)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NewPostSheet(model: AppModel, close: () -> Unit) {
    val title = rememberTextFieldState()
    val typed = rememberTextFieldState()
    val good = rememberTextFieldState()
    val picked = remember { androidx.compose.runtime.mutableStateListOf<ExDraft>() }
    val avoid = remember { androidx.compose.runtime.mutableStateListOf<String>() }
    var day by remember { mutableStateOf(today()) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val private = model.postPrivate
    // your earlier workouts fill in sets, reps and weight
    LaunchedEffect(Unit) { model.loadMine() }
    val q = typed.text.toString().trim()
    val suggestions = remember(q, model.posts.size, model.myWorkouts, model.myPosts) { app.setmate.suggestExercises(q, model.exerciseNames()) }

    fun pick(n: String) {
        val name = n.trim().take(60).replaceFirstChar { it.uppercase() }
        if (name.isEmpty()) return
        val last = app.setmate.lastLift(name, model.history())
        picked += ExDraft(
            name,
            TextFieldState(last?.sets?.takeIf { it > 0 }?.toString() ?: "3"),
            TextFieldState(last?.reps?.ifEmpty { null } ?: "10"),
            TextFieldState(last?.kg?.takeIf { it > 0 }?.let { app.setmate.fmt1(it) } ?: ""),
            last,
        )
        typed.clearText()
    }

    SheetFrame("Add a workout", close, tall = true) {
        Segmented(listOf(false to "Public", true to "Private"), private, { model.choosePrivate(it) })
        Gap(8.dp)
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 2.dp)) {
            Icon(if (private) Icons.Lock else Icons.Public, tint = C.muted, size = 16.dp)
            HGap(8.dp)
            Note(
                if (private) "Only you can see it. It’s saved in your profile, where you can follow your progress."
                else "Everyone on Setmate sees it in the feed. It counts toward your progress too.",
                Modifier.weight(1f),
            )
        }
        Gap(18.dp)
        Field(title, label = "Workout name", placeholder = "e.g. Pull day", maxLength = 60, imeAction = ImeAction.Next)
        Gap(18.dp)
        Txt("Exercises", Ty.label, C.muted, Modifier.padding(start = 2.dp, bottom = 6.dp))
        picked.forEach { x -> androidx.compose.runtime.key(x) {
            Column(Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(RoundedCornerShape(16.dp)).background(C.raised).padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Txt(x.name, Ty.bodyStrong, maxLines = 2)
                        if (x.last != null && x.last.detail.isNotEmpty()) Txt("Last time: ${x.last.detail}", Ty.tiny, C.muted, maxLines = 1)
                    }
                    IconBtn(Icons.Close, "Remove ${x.name}", { picked.remove(x) }, tint = C.muted, size = 40.dp, iconSize = 18.dp)
                }
                Gap(6.dp)
                Row(Modifier.padding(end = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Field(x.sets, Modifier.weight(0.9f), label = "Sets", kind = FieldKind.Number, maxLength = 2, fill = C.surface)
                    Field(x.reps, Modifier.weight(1.1f), label = "Reps", maxLength = 8, fill = C.surface)
                    Field(x.kg, Modifier.weight(1.3f), label = "Weight", kind = FieldKind.Decimal, maxLength = 6, suffix = "kg", fill = C.surface)
                }
            }
        } }
        if (picked.isNotEmpty()) {
            Note("Reps can be a time, like 45s. Leave the weight empty for bodyweight exercises.")
            Gap(10.dp)
        }
        Field(
            typed, placeholder = if (picked.isEmpty()) "Type to search, e.g. sq for squat" else "Add another exercise", leading = Icons.Search, maxLength = 60, imeAction = ImeAction.Done,
            onSubmit = { pick(suggestions.firstOrNull() ?: q) },
        )
        if (q.isNotEmpty()) {
            Gap(6.dp)
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(C.raised)) {
                suggestions.forEach { n ->
                    Row(
                        Modifier.fillMaxWidth().defaultMinSize(minHeight = 46.dp).tap { pick(n) }.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Txt(n, Ty.body, modifier = Modifier.weight(1f))
                        if (model.mediaUrl(n) != null) Txt("Animation", Ty.tiny, C.muted)
                    }
                }
                if (suggestions.none { it.equals(q, ignoreCase = true) }) {
                    Row(Modifier.fillMaxWidth().defaultMinSize(minHeight = 46.dp).tap { pick(q) }.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Plus, tint = C.ink, size = 18.dp)
                        HGap(8.dp)
                        Txt("Add “$q”", Ty.bodyStrong)
                    }
                }
            }
        }
        Gap(18.dp)
        if (private) {
            Field(good, label = "Notes", placeholder = "How did it feel? Anything to remember next time?", lines = 3, maxLength = 300)
            Gap(14.dp)
            Txt("Date", Ty.label, C.muted, Modifier.padding(start = 2.dp, bottom = 6.dp))
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(C.raised), verticalAlignment = Alignment.CenterVertically) {
                IconBtn(Icons.Left, "Day before", { day = app.setmate.dayOffset(day, -1) })
                Txt(app.setmate.dayLabel(day), Ty.bodyStrong, modifier = Modifier.weight(1f), align = TextAlign.Center)
                IconBtn(Icons.Right, "Day after", { day = app.setmate.dayOffset(day, 1) }, enabled = day < today())
            }
        } else {
            Field(good, label = "What is it good for?", placeholder = "Who is it for and what does it build?", lines = 3, maxLength = 300)
            Gap(18.dp)
            Txt("Go easy if you have an injury in", Ty.label, C.muted, Modifier.padding(start = 2.dp, bottom = 8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                app.setmate.BODY_PARTS.forEach { part ->
                    val on = part in avoid
                    Chip(part, selected = on, onClick = { if (on) avoid.remove(part) else avoid += part })
                }
            }
            Gap(8.dp)
            Note("Injury tags are friendly tips, not medical advice.")
        }
        Gap(20.dp)
        Btn(if (private) "Save private workout" else "Post workout", {
            if (busy) return@Btn
            busy = true
            scope.launch {
                val ex = picked.map { app.setmate.exerciseLine(it.name, it.sets.text.toString(), it.reps.text.toString(), it.kg.text.toString()) }
                val ok = if (private) model.savePrivate(title.text.toString(), ex, good.text.toString(), day)
                else model.publish(title.text.toString(), ex, good.text.toString(), app.setmate.BODY_PARTS.filter { it in avoid })
                if (ok) close()
                busy = false
            }
        }, Modifier.fillMaxWidth(), busy = busy, icon = if (private) Icons.Lock else null)
    }
}

@Composable
fun SendWorkoutSheet(model: AppModel, post: Post, close: () -> Unit) {
    val text = rememberTextFieldState()
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    SheetFrame("Send your workout to ${post.author.n}", close) {
        Note("They’ll see it in the comments on this post.")
        Gap(14.dp)
        Field(text, label = "Your workout", placeholder = "Name it, then list your exercises and sets", lines = 6, maxLength = 2000)
        Gap(18.dp)
        Btn("Send workout", {
            if (text.text.isBlank()) {
                model.toast("Write your workout first")
                return@Btn
            }
            busy = true
            scope.launch {
                if (model.addComment(post, text.text.toString(), workout = true)) close()
                busy = false
            }
        }, Modifier.fillMaxWidth(), busy = busy)
    }
}

@Composable
fun DeletePostSheet(model: AppModel, id: String, close: () -> Unit) {
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    SheetFrame("Delete this workout?", close) {
        Txt("It disappears from everyone’s feed, together with its comments.", Ty.body, C.muted)
        Gap(20.dp)
        Btn("Delete workout", {
            busy = true
            scope.launch {
                if (model.deletePost(id)) close()
                busy = false
            }
        }, Modifier.fillMaxWidth(), kind = BtnKind.Danger, busy = busy)
        Gap(10.dp)
        Btn("Keep it", close, Modifier.fillMaxWidth(), kind = BtnKind.Secondary)
    }
}

@Composable
fun GuideSheet(model: AppModel, raw: String, close: () -> Unit) {
    val name = cleanExercise(raw)
    val g = app.setmate.guideFor(name)
    val title = g?.name ?: name
    val url = model.mediaUrl(title)
    SheetFrame(title, close) {
        Box(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(C.raised).let { if (url != null) it.height(260.dp) else it },
            contentAlignment = Alignment.Center,
        ) {
            if (url != null) {
                app.setmate.platform.ExerciseVideo(url, "$title demonstration", Modifier.fillMaxWidth().height(260.dp))
            } else {
                Column(Modifier.padding(vertical = 34.dp).semantics { contentDescription = "No animation for this exercise yet" }, horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.NoImage, tint = C.faint, size = 36.dp)
                    Gap(8.dp)
                    Txt("No animation yet", Ty.label, C.muted)
                }
            }
        }
        Heading("Tips for good form", top = 22.dp)
        (g?.tips ?: app.setmate.GENERAL_TIPS).forEach { tip ->
            Row(Modifier.padding(bottom = 10.dp)) {
                Box(Modifier.padding(top = 9.dp).width(8.dp).height(8.dp).clip(CircleShape).background(C.accent))
                HGap(12.dp)
                Txt(tip, Ty.body, modifier = Modifier.weight(1f))
            }
        }
        Gap(12.dp)
        Btn("Done", close, Modifier.fillMaxWidth(), kind = BtnKind.Secondary)
    }
}

@Composable
internal fun CenterNote(text: String) {
    Txt(text, Ty.small, C.muted, Modifier.fillMaxWidth().padding(vertical = 18.dp), align = TextAlign.Center)
}
