package app.setmate

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

// shortcut: no calendar, photo check-ins or buddy feed here yet; those stay on the web app until they're ported
@Composable
fun BuddiesScreen(st: AppState) {
    val buddies = remember { mutableStateListOf<Person>() }
    val incoming = remember { mutableStateListOf<Request>() }
    val outgoing = remember { mutableStateListOf<Request>() }
    val days = remember { mutableStateMapOf<String, Int>() }
    var q by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<Person>?>(null) }
    var tick by remember { mutableStateOf(0) }
    val me = st.account?.uid ?: ""
    val min = (st.me["min"] as? Number)?.toInt() ?: 3

    LaunchedEffect(tick) {
        st.run {
            val (i, o) = Repo.requests()
            incoming.clear(); incoming.addAll(i); outgoing.clear(); outgoing.addAll(o)
            val b = Repo.buddies()
            buddies.clear(); buddies.addAll(b)
            days[me] = gymDays7(Repo.checkinDays(me))
            b.forEach { p -> days[p.uid] = runCatching { gymDays7(Repo.checkinDays(p.uid)) }.getOrDefault(0) }
        }
    }
    LaunchedEffect(q) {
        if (q.trim().removePrefix("@").length < 2) { results = null; return@LaunchedEffect }
        delay(300) // search a moment after typing stops
        st.run { results = Repo.searchPeople(q) }
    }
    val myCard = Person(me, st.name, st.account?.username ?: "", st.myColor)

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        if (incoming.isNotEmpty()) {
            Label("Buddy requests")
            incoming.forEach { r ->
                PersonRow(r.fromN.ifEmpty { "@" + r.fromU }, "@${r.fromU} wants to be your gym buddy", r.fromC) {
                    Chip("Accept", true) { st.run { Repo.acceptRequest(r.from, outgoing.any { it.to == r.from }); st.toast("You’re now gym buddies"); tick++ } }
                    TextButton({ st.run { Repo.declineRequest(r.from); tick++ } }) { Text("×", color = P.mut, fontSize = 18.sp) }
                }
            }
        }
        Label("Find your friends")
        Field(q, { q = it }, "Search by name or @username")
        results?.let { list ->
            if (list.isEmpty()) Hint("No one found for “${q.trim()}”. Ask your friend for their username.", Modifier.padding(bottom = 8.dp))
            list.forEach { p ->
                PersonRow(p.n.ifEmpty { "@" + p.u }, "@${p.u}", p.c) {
                    when {
                        buddies.any { it.uid == p.uid } -> Hint("In your group")
                        incoming.any { it.from == p.uid } -> Chip("Accept", true) { st.run { Repo.acceptRequest(p.uid, false); tick++ } }
                        outgoing.any { it.to == p.uid } -> Chip("Requested", true) { st.run { Repo.cancelRequest(p.uid); tick++ } }
                        else -> Chip("Add") { st.run { Repo.sendRequest(p, myCard); st.toast("Request sent to @${p.u}"); tick++ } }
                    }
                }
            }
        }
        Label("Your group")
        val wk = weekKey()
        MemberRow(st.displayName + "  (you)", hex(st.myColor), days[me] ?: 0, min, challengeFor(me), st.me["chDone"] == wk,
            onDone = { st.saveMe(mapOf("chDone" to wk)); st.run { Repo.savePublic(st.account!!.username, st.name, wk) } })
        buddies.forEach { b ->
            MemberRow(b.n.ifEmpty { "@" + b.u }, hex(b.c), days[b.uid] ?: 0, min, challengeFor(b.uid), b.chW == wk,
                onRemove = { st.run { Repo.removeBuddy(b.uid); tick++ } })
        }
        if (buddies.isEmpty()) Hint("Search for your friends above and add them. They become your buddies when they accept.", Modifier.padding(bottom = 8.dp))
        Card {
            Text("Minimum gym days per week", color = P.ink, fontWeight = FontWeight.SemiBold)
            Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                GhostButton("−") { st.saveMe(mapOf("min" to (min - 1).coerceAtLeast(1))) }
                Text("$min", color = P.ink, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(44.dp), textAlign = TextAlign.Center)
                GhostButton("+") { st.saveMe(mapOf("min" to (min + 1).coerceAtMost(7))) }
            }
            Hint("Anyone below this gets the week’s challenge. Only check-ins shared with buddies count for them.")
        }
        if (outgoing.isNotEmpty()) {
            Label("Sent requests")
            outgoing.forEach { r -> PersonRow(r.toN.ifEmpty { "@" + r.toU }, "Waiting for @${r.toU} to accept", r.toC) { GhostButton("Cancel") { st.run { Repo.cancelRequest(r.to); tick++ } } } }
        }
    }
}

@Composable
private fun PersonRow(name: String, sub: String, color: String, actions: @Composable () -> Unit) {
    Card(padding = 12.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(name, hex(color))
            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                Text(name, color = P.ink, fontWeight = FontWeight.SemiBold)
                Hint(sub)
            }
            actions()
        }
    }
}

@Composable
private fun MemberRow(name: String, color: androidx.compose.ui.graphics.Color, days: Int, min: Int, challenge: String, done: Boolean, onDone: (() -> Unit)? = null, onRemove: (() -> Unit)? = null) {
    val low = days < min
    Card(padding = 12.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(name, color)
            Text(name, color = P.ink, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f).padding(start = 10.dp))
            Chip("$days of $min days", low, color = P.bad)
            if (onRemove != null) TextButton(onRemove) { Text("×", color = P.mut, fontSize = 18.sp) }
        }
        if (low) Column(Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(18.dp))
            .background((if (done) P.ok else P.bad).copy(alpha = 0.12f)).padding(12.dp)) {
            Text(if (done) "Challenge done" else "This week’s challenge", color = if (done) P.ok else P.bad, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Text(challenge, color = P.ink, fontSize = 14.sp)
            if (onDone != null && !done) GhostButton("Mark as done", Modifier.padding(top = 6.dp), onDone)
        }
    }
}
