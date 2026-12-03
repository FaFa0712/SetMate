package app.setmate

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.google.firebase.firestore.DocumentSnapshot
import java.time.LocalTime

private val REACTIONS = listOf("💪" to "Strong", "🔥" to "Fire", "👏" to "Respect")
private val PARTS = listOf("Lower back", "Knees", "Shoulders", "Wrists", "Neck", "Elbows", "Hips", "Ankles")

@Composable
fun FeedScreen(st: AppState) {
    val posts = remember { mutableStateListOf<Post>() }
    var last by remember { mutableStateOf<DocumentSnapshot?>(null) }
    var more by remember { mutableStateOf(false) }
    var loaded by remember { mutableStateOf(false) }
    var following by remember { mutableStateOf(false) }
    var open by remember { mutableStateOf<Post?>(null) }
    var deleting by remember { mutableStateOf<Post?>(null) }
    val me = st.account?.uid ?: ""
    @Suppress("UNCHECKED_CAST") val fol = (st.me["fol"] as? List<String>) ?: emptyList()

    fun load(next: Boolean) = st.run {
        val (list, l, m) = Repo.feed(if (next) last else null)
        if (!next) posts.clear()
        posts.addAll(list.filter { p -> posts.none { it.id == p.id } })
        last = l; more = m; loaded = true
    }
    LaunchedEffect(Unit) { load(false) }

    val shown = if (following) posts.filter { it.uid == me || it.handle in fol } else posts
    LazyColumn(Modifier.fillMaxSize()) {
        item {
            val h = LocalTime.now().hour
            val hi = when { h < 5 -> "Late night"; h < 12 -> "Good morning"; h < 18 -> "Good afternoon"; else -> "Good evening" }
            Text("$hi,", color = P.ink, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Text(st.displayName, color = P.act, fontSize = 28.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 14.dp))
            SegTabs(listOf("Everyone", "Following"), if (following) 1 else 0) { following = it == 1 }
            if (!loaded) Hint("Loading workouts…")
            if (loaded && shown.isEmpty()) Card(padding = 22.dp) {
                Text(if (following) "Nobody here yet" else "No workouts yet", color = P.ink, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                Hint(if (following) "Follow people from their posts to see them here." else "Be the first to share a session with everyone on Setmate.", Modifier.padding(vertical = 8.dp))
                if (!following) PillButton("Post a workout") { st.posting = true }
            }
        }
        items(shown, key = { it.id }) { p ->
            PostCard(st, p, fol, onComments = { open = p }, onDelete = { deleting = p }, onChange = { np -> posts[posts.indexOfFirst { it.id == np.id }] = np })
        }
        if (more && !following) item { GhostButton("Load more workouts", Modifier.fillMaxWidth().padding(bottom = 12.dp)) { load(true) } }
    }

    open?.let { p -> CommentsDialog(st, p, { open = null }) { n -> posts[posts.indexOfFirst { it.id == p.id }] = p.copy(cc = p.cc + n) } }
    deleting?.let { p ->
        AlertDialog({ deleting = null }, title = { Text("Delete this workout?") }, text = { Text("It disappears from everyone’s feed, together with its comments.") },
            confirmButton = { TextButton({ deleting = null; st.run { Repo.deletePost(p.id); posts.removeAll { it.id == p.id }; st.toast("Workout deleted") } }) { Text("Delete", color = P.bad) } },
            dismissButton = { TextButton({ deleting = null }) { Text("Keep it") } })
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PostCard(st: AppState, p: Post, fol: List<String>, onComments: () -> Unit, onDelete: () -> Unit, onChange: (Post) -> Unit) {
    val me = st.account?.uid ?: ""
    val mine = p.rx[me] ?: emptyList()
    Card {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(p.name, hex(p.color))
            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                Text(p.name, color = P.ink, fontWeight = FontWeight.SemiBold)
                Hint("${since(p.at)} · ${p.ex.size} exercises")
            }
            if (p.uid == me) TextButton(onDelete) { Text("Delete", color = P.mut, fontSize = 13.sp) }
            else {
                val on = p.handle in fol
                Chip(if (on) "Following" else "Follow", on) { st.saveMe(mapOf("fol" to if (on) fol - p.handle else fol + p.handle)) }
            }
        }
        Text(p.title, color = P.ink, fontSize = 21.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 10.dp, bottom = 8.dp))
        p.ex.forEachIndexed { i, x ->
            val (n, sr) = exerciseParts(x)
            Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("%02d".format(i + 1), color = P.mut, fontSize = 12.sp, modifier = Modifier.width(26.dp))
                Text(n, color = P.ink, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                if (sr.isNotEmpty()) Box(Modifier.clip(CircleShape).background(P.panel).padding(horizontal = 10.dp, vertical = 3.dp)) { Text(sr, color = P.act, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
            }
        }
        if (p.good.isNotBlank()) Column(Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(18.dp)).background(P.ok.copy(alpha = 0.12f)).padding(12.dp)) {
            Text("GOOD FOR", color = P.ok, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Text(p.good, color = P.ink, fontSize = 14.sp)
        }
        if (p.avoid.isNotEmpty()) FlowRow(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.Center) {
            Text("GO EASY WITH  ", color = P.bad, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 7.dp))
            p.avoid.forEach { Chip(it) }
        }
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            REACTIONS.forEach { (e, label) ->
                val count = p.rx.values.count { e in it }
                Chip("$label $count", e in mine) {
                    val next = if (e in mine) mine - e else mine + e
                    onChange(p.copy(rx = p.rx + (me to next)))
                    st.run({ st.toast(it); onChange(p) }) { Repo.react(p.id, next) }
                }
            }
            Spacer(Modifier.weight(1f))
            Chip("${p.cc} comments", onClick = onComments)
        }
    }
}

@Composable
fun CommentsDialog(st: AppState, p: Post, onClose: () -> Unit, onAdded: (Int) -> Unit) {
    val list = remember { mutableStateListOf<Comment>() }
    var text by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    LaunchedEffect(p.id) { st.run { list.addAll(Repo.comments(p.id)); loading = false } }
    AlertDialog(onClose, title = { Text(p.title) }, text = {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            if (loading) Hint("Loading comments…")
            if (!loading && list.isEmpty()) Hint("No comments yet. Say something nice.")
            list.forEach { c ->
                Column(Modifier.fillMaxWidth().padding(bottom = 6.dp).clip(RoundedCornerShape(16.dp)).background(if (c.k) Violet.copy(alpha = 0.14f) else P.panel).padding(10.dp)) {
                    Text(c.n + (if (c.k) "  · sent a workout" else ""), color = P.ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Text(c.t, color = P.ink, fontSize = 14.sp)
                }
            }
            Field(text, { text = it }, "Add a comment", singleLine = false)
        }
    }, confirmButton = {
        TextButton({
            val t = text.trim()
            if (t.isNotEmpty()) st.run {
                val pending = Repo.addComment(p.id, st.displayName, t)
                list.add(Comment(st.displayName, t, false, System.currentTimeMillis())); text = ""; onAdded(1)
                if (pending) st.toast("Saved. It syncs when you’re back online")
            }
        }) { Text("Send", color = P.act) }
    }, dismissButton = { TextButton(onClose) { Text("Close") } })
}

/** Post a workout: type a letter or two to pick exercises, then sets × reps. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PostWorkoutScreen(st: AppState) {
    var title by remember { mutableStateOf("") }
    var q by remember { mutableStateOf("") }
    var good by remember { mutableStateOf("") }
    val ex = remember { mutableStateListOf<Triple<String, String, String>>() } // name, sets, reps
    val avoid = remember { mutableStateListOf<String>() }
    var busy by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Post a workout", color = P.ink, fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            TextButton({ st.posting = false }) { Text("Cancel", color = P.mut) }
        }
        Field(title, { title = it.take(60) }, "Workout name (e.g. Pull day)")
        Label("Exercises")
        ex.forEachIndexed { i, (n, s, r) ->
            Row(Modifier.fillMaxWidth().padding(bottom = 6.dp).clip(RoundedCornerShape(18.dp)).background(P.card).padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(n, color = P.ink, modifier = Modifier.weight(1f))
                Field(s, { ex[i] = Triple(n, it.take(2), r) }, "Sets", Modifier.width(72.dp), number = true)
                Text(" × ", color = P.mut)
                Field(r, { ex[i] = Triple(n, s, it.take(8)) }, "Reps", Modifier.width(80.dp))
                TextButton({ ex.removeAt(i) }) { Text("×", color = P.mut, fontSize = 18.sp) }
            }
        }
        Field(q, { q = it }, "Type to search, e.g. sq for squat")
        val sug = suggest(q)
        if (q.isNotBlank()) FlowRow {
            sug.forEach { n -> Chip(n) { ex.add(Triple(n, "3", "10")); q = "" } }
            if (sug.none { it.equals(q.trim(), true) }) Chip("Add “${q.trim()}”", color = Green) { ex.add(Triple(q.trim().replaceFirstChar { it.uppercase() }, "3", "10")); q = "" }
        }
        Spacer(Modifier.height(8.dp))
        Field(good, { good = it.take(300) }, "What is it good for?", singleLine = false)
        Label("Go easy if you have an injury in")
        FlowRow { PARTS.forEach { pt -> Chip(pt, pt in avoid, color = P.bad) { if (pt in avoid) avoid.remove(pt) else avoid.add(pt) } } }
        Hint("Injury tags are friendly tips, not medical advice.", Modifier.padding(vertical = 8.dp))
        PillButton("Post workout", Modifier.fillMaxWidth().padding(bottom = 24.dp), enabled = !busy) {
            val lines = ex.map { (n, s, r) -> if (s.toIntOrNull() != null && r.isNotBlank()) "$n ${s.toInt()}×${r.trim()}" else n }
            if (title.isBlank() || lines.isEmpty()) { st.toast("Add a workout name and at least one exercise"); return@PillButton }
            busy = true
            st.run({ st.toast(it); busy = false }) {
                val pending = Repo.createPost(st.author(), title.trim(), lines, good.trim().ifEmpty { "No description yet." }, avoid.toList())
                st.toast(if (pending) "Saved on your phone. It goes live when you’re back online" else "Workout posted for everyone")
                st.posting = false; st.tab = 0
            }
        }
    }
}
