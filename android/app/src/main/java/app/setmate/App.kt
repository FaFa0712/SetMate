package app.setmate

import android.content.Context
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val resumed = mutableIntStateOf(0) // bumps when you come back to the app

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { App(resumed.intValue) }
    }

    override fun onResume() {
        super.onResume()
        resumed.intValue++
    }
}

/** Everything the screens share: who is signed in and their profile. */
class AppState(val ctx: Context, val scope: CoroutineScope) {
    var account by mutableStateOf<Account?>(null)
    var me by mutableStateOf<Map<String, Any?>>(emptyMap())
    var screen by mutableStateOf("loading") // loading, login, setup, main
    var tab by mutableStateOf(0) // 0 feed, 1 buddies, 2 food, 3 profile
    var posting by mutableStateOf(false)
    var theme by mutableStateOf(ctx.getSharedPreferences("setmate", 0).getString("theme", "system") ?: "system")

    fun toast(msg: String) = Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()

    /** Runs a Firebase call; shows a friendly message if it fails. */
    fun run(onError: (String) -> Unit = ::toast, block: suspend () -> Unit) = scope.launch {
        try { block() } catch (e: Exception) { onError(Repo.friendly(e)) }
    }

    @Suppress("UNCHECKED_CAST")
    fun sub(key: String): Map<String, Any?> = (me[key] as? Map<String, Any?>) ?: emptyMap()
    val name get() = (me["name"] as? String)?.trim().orEmpty()
    val displayName get() = name.ifEmpty { "@" + (account?.username ?: "") }
    val myColor get() = colorFor(account?.uid ?: "")
    fun author() = mapOf("n" to displayName, "u" to (account?.username ?: ""), "c" to myColor)

    /** Changes profile fields locally and saves them ("m.weight", "cal" ...). */
    fun saveMe(fields: Map<String, Any?>) {
        val m = me.toMutableMap()
        fields.forEach { (k, v) ->
            if ('.' in k) {
                val (a, b) = k.split('.', limit = 2)
                m[a] = sub(a).toMutableMap().apply { put(b, v) }
            } else m[k] = v
        }
        me = m
        run { Repo.saveMe(fields) }
    }

    suspend fun load() {
        val a = Repo.load()
        if (a.username.isBlank()) { screen = "setup"; return }
        account = a
        me = a.me
        screen = "main"
        Repo.savePublic(a.username, name, me["chDone"] as? String ?: "")
    }

    fun chooseTheme(t: String) {
        theme = t
        ctx.getSharedPreferences("setmate", 0).edit().putString("theme", t).apply()
    }
}

@Composable
fun App(resumed: Int) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val st = remember { AppState(ctx, scope) }
    val dark = when (st.theme) { "dark" -> true; "light" -> false; else -> isSystemInDarkTheme() }

    // Start: open the saved login, or show the log in screen
    LaunchedEffect(Unit) {
        Firebase.auth.addAuthStateListener { a ->
            if (a.currentUser == null && st.screen != "login") { st.account = null; st.screen = "login" }
        }
        if (Repo.signedIn) st.run({ st.toast(it); st.screen = "login" }) { st.load() } else st.screen = "login"
    }
    // Coming back to the app: check the login is still valid
    LaunchedEffect(resumed) { if (st.account != null) runCatching { Repo.checkSession() } }

    SetmateTheme(dark) {
        RingsBackground {
            Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
                when (st.screen) {
                    "login" -> AuthScreen(st)
                    "setup" -> SetupScreen(st)
                    "main" -> MainScreen(st)
                    else -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Mark(64.dp) }
                }
            }
        }
    }
}

@Composable
fun Header(st: AppState) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Mark()
        Text("Setmate", Modifier.padding(start = 10.dp), color = P.ink, fontSize = 24.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp)
    }
}

@Composable
fun MainScreen(st: AppState) {
    BackHandler(st.posting || st.tab != 0) { if (st.posting) st.posting = false else st.tab = 0 }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Header(st)
            Box(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                if (st.posting) PostWorkoutScreen(st)
                else when (st.tab) {
                    0 -> FeedScreen(st)
                    1 -> BuddiesScreen(st)
                    2 -> FoodScreen(st)
                    else -> ProfileScreen(st)
                }
            }
            Spacer(Modifier.height(86.dp))
        }
        if (!st.posting) BottomNav(st, Modifier.align(Alignment.BottomCenter))
    }
}

/** A floating pill, with the + button sitting in a ring. */
@Composable
fun BottomNav(st: AppState, modifier: Modifier) {
    Row(modifier.navigationBarsPadding().padding(12.dp).fillMaxWidth().clip(CircleShape).background(P.card).border(1.dp, P.line, CircleShape)
        .padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        @Composable
        fun item(i: Int, label: String) {
            Column(Modifier.weight(1f).clip(CircleShape).clickable { st.tab = i }.padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(label, color = if (st.tab == i) P.act else P.mut, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Box(Modifier.padding(top = 4.dp).size(5.dp).clip(CircleShape).background(if (st.tab == i) P.act else Color.Transparent))
            }
        }
        item(0, "Feed")
        item(1, "Buddies")
        Box(Modifier.size(58.dp).offset(y = (-14).dp).border(1.dp, P.line, CircleShape).padding(5.dp).clip(CircleShape).background(Violet)
            .clickable { st.posting = true }, contentAlignment = Alignment.Center) {
            Text("+", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Light)
        }
        item(2, "Food")
        item(3, "Profile")
    }
}

// ---- Log in, sign up, forgot password ----
@Composable
fun AuthScreen(st: AppState) {
    var signup by remember { mutableStateOf(false) }
    var email by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var err by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(36.dp))
        Mark(68.dp)
        Text("Setmate", Modifier.padding(top = 14.dp), color = P.ink, fontSize = 30.sp, fontWeight = FontWeight.Bold)
        Hint("Train together. Eat smarter. Get stronger.", Modifier.padding(top = 6.dp, bottom = 22.dp))
        Card(padding = 20.dp) {
            Text(if (signup) "Create your account" else "Welcome back", color = P.ink, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(12.dp))
            Field(email, { email = it }, "Email")
            if (signup) Field(username, { username = it }, "Username (e.g. maya_lifts)")
            Field(password, { password = it }, "Password", password = true)
            if (signup) Hint("At least 8 characters. By signing up you agree to the terms at setmate.web.app.")
            if (!signup) TextButton({
                if (email.isBlank()) err = "Enter your email above first"
                else st.run({ err = it }) { Repo.resetPassword(email); err = ""; st.toast("If that email has an account, a reset link is on its way") }
            }, Modifier.align(Alignment.End)) { Text("Forgot password?", color = P.act) }
            if (err.isNotEmpty()) Text(err, color = P.bad, fontSize = 14.sp, modifier = Modifier.padding(vertical = 6.dp))
            PillButton(if (signup) "Sign up" else "Log in", Modifier.fillMaxWidth().padding(top = 6.dp), enabled = !busy) {
                busy = true; err = ""
                st.run({ err = it; busy = false }) {
                    if (signup) Repo.register(email, username, password) else Repo.login(email, password)
                    st.load()
                    st.toast(if (signup) "Account created" else "Logged in")
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                Hint(if (signup) "Already have an account?" else "New to Setmate?")
                TextButton({ signup = !signup; err = "" }) { Text(if (signup) "Log in" else "Create an account", color = P.act, fontWeight = FontWeight.SemiBold) }
            }
        }
    }
}

/** For an account whose sign-up was interrupted: choose the username now. */
@Composable
fun SetupScreen(st: AppState) {
    var username by remember { mutableStateOf("") }
    var err by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(36.dp))
        Mark(68.dp)
        Text("Almost there", Modifier.padding(top = 14.dp), color = P.ink, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Hint("Your sign-up didn’t finish. Choose a username to start using Setmate.", Modifier.padding(top = 6.dp, bottom = 20.dp))
        Card(padding = 20.dp) {
            Field(username, { username = it }, "Username")
            if (err.isNotEmpty()) Text(err, color = P.bad, fontSize = 14.sp)
            PillButton("Continue", Modifier.fillMaxWidth().padding(top = 8.dp)) { st.run({ err = it }) { Repo.finishSetup(username); st.load() } }
            TextButton({ Repo.logout() }, Modifier.align(Alignment.CenterHorizontally)) { Text("Log out", color = P.act) }
        }
    }
}
