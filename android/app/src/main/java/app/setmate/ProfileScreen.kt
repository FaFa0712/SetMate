package app.setmate

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// shortcut: personal records, supplements, change email and feedback live on the web app only for now
@Composable
fun ProfileScreen(st: AppState) {
    var name by remember { mutableStateOf(st.name) }
    var dialog by remember { mutableStateOf("") } // "", "password", "delete"
    val m = st.sub("m")
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
        Avatar(st.displayName, Violet, 72.dp)
        Text("@${st.account?.username}", color = P.mut, modifier = Modifier.padding(top = 8.dp, bottom = 8.dp))
        Field(name, { name = it.take(30) }, "Your name")
        if (name.trim() != st.name) PillButton("Save name", Modifier.fillMaxWidth()) {
            st.saveMe(mapOf("name" to name.trim()))
            st.run { Repo.savePublic(st.account!!.username, name.trim(), st.me["chDone"] as? String ?: "") }
        }
        Label("Measurements")
        Row {
            Field((m["height"] ?: "").toString(), { st.saveMe(mapOf("m.height" to it.take(5))) }, "Height cm", Modifier.weight(1f).padding(end = 6.dp), number = true)
            Field((m["weight"] ?: "").toString(), { st.saveMe(mapOf("m.weight" to it.take(5))) }, "Weight kg", Modifier.weight(1f), number = true)
        }
        Label("Appearance")
        SegTabs(listOf("Same as phone", "Light", "Dark"), listOf("system", "light", "dark").indexOf(st.theme).coerceAtLeast(0)) {
            st.chooseTheme(listOf("system", "light", "dark")[it])
        }
        Label("Account")
        Card {
            Text(st.account?.email ?: "", color = P.ink)
            Row(Modifier.padding(top = 8.dp)) {
                GhostButton("Change password", Modifier.padding(end = 8.dp)) { dialog = "password" }
                GhostButton("Log out") { Repo.logout() }
            }
        }
        Card {
            Text("More on the web app", color = P.ink, fontWeight = FontWeight.SemiBold)
            Hint("Gym calendar with photo check-ins, buddy feed, exercise animations, records, terms and conditions.", Modifier.padding(vertical = 6.dp))
            GhostButton("Open setmate.web.app") { st.ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://setmate.web.app")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
        TextButton({ dialog = "delete" }) { Text("Delete my account", color = P.bad, fontWeight = FontWeight.SemiBold) }
    }

    if (dialog == "password") PasswordDialog(st) { dialog = "" }
    if (dialog == "delete") DeleteDialog(st) { dialog = "" }
}

@Composable
private fun PasswordDialog(st: AppState, onClose: () -> Unit) {
    var cur by remember { mutableStateOf("") }
    var next by remember { mutableStateOf("") }
    var err by remember { mutableStateOf("") }
    AlertDialog(onClose, title = { Text("Change password") }, text = {
        Column {
            Field(cur, { cur = it }, "Current password", password = true)
            Field(next, { next = it }, "New password (8+ characters)", password = true)
            if (err.isNotEmpty()) Text(err, color = P.bad, fontSize = 14.sp)
        }
    }, confirmButton = { TextButton({ st.run({ err = it }) { Repo.changePassword(cur, next); st.toast("Password changed"); onClose() } }) { Text("Change", color = P.act) } },
        dismissButton = { TextButton(onClose) { Text("Cancel") } })
}

@Composable
private fun DeleteDialog(st: AppState, onClose: () -> Unit) {
    var pw by remember { mutableStateOf("") }
    var err by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    AlertDialog(onClose, title = { Text("Delete your account?") }, text = {
        Column {
            Text("This removes @${st.account?.username}, your profile, workouts, buddies, check-ins and food log. It can’t be undone.")
            Field(pw, { pw = it }, "Your password", password = true)
            if (err.isNotEmpty()) Text(err, color = P.bad, fontSize = 14.sp)
        }
    }, confirmButton = {
        TextButton({ busy = true; st.run({ err = it; busy = false }) { Repo.deleteAccount(pw) } }, enabled = !busy) { Text("Delete my account", color = P.bad) }
    }, dismissButton = { TextButton(onClose) { Text("Keep my account") } })
}
