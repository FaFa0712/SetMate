package app.setmate.ui

import app.setmate.quietly
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.setmate.AppModel
import app.setmate.QuoteBlock
import app.setmate.Sheet
import app.setmate.explain
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
private fun AuthColumn(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).imePadding(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 440.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp, vertical = 28.dp),
        ) { content() }
    }
}

@Composable
private fun Brand(title: String, line: String) {
    Barbell(days = 4, min = 4, height = 64.dp)
    Gap(26.dp)
    Txt(title, Ty.display.copy(fontSize = 40.sp, lineHeight = 44.sp), modifier = Modifier.semantics { heading() })
    Gap(8.dp)
    Txt(line, Ty.body, C.muted)
}

@Composable
fun AuthScreen(model: AppModel) {
    var signUp by rememberSaveable { mutableStateOf(false) }
    val email = rememberTextFieldState()
    val username = rememberTextFieldState()
    val password = rememberTextFieldState()
    var error by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val emailFocus = remember { FocusRequester() }
    AutoFocus(emailFocus, enabled = platformHasKeyboard())

    fun submit() {
        if (busy) return
        error = ""
        busy = true
        scope.launch {
            try {
                if (signUp) model.register(email.text.toString(), username.text.toString(), password.text.toString())
                else model.signIn(email.text.toString(), password.text.toString())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                error = explain(e)
            } finally {
                busy = false
            }
        }
    }

    fun forgot() {
        val em = email.text.toString().trim()
        if (em.isEmpty()) {
            error = "Enter your email above first"
            quietly { emailFocus.requestFocus() }
            return
        }
        scope.launch {
            try {
                model.repo.resetPassword(em)
                error = ""
                model.toast("If that email has an account, a reset link is on its way")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                error = explain(e)
            }
        }
    }

    AuthColumn {
        if (model.signedOutNote) {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(C.accent.copy(alpha = if (C.dark) 0.22f else 0.12f)).padding(16.dp)) {
                Txt("You were logged out", Ty.bodyStrong, C.ink)
                Gap(2.dp)
                Txt("Your password was changed or your account was signed out on another device. Please log in again.", Ty.small, C.ink)
            }
            Gap(24.dp)
        }
        Brand("Setmate", "Train together. Eat smarter. Get stronger.")
        Gap(32.dp)
        Block(padding = 20.dp) {
            Txt(if (signUp) "Create your account" else "Welcome back", Ty.title.copy(fontSize = 20.sp), modifier = Modifier.semantics { heading() })
            Gap(4.dp)
            Txt(
                if (signUp) "Your workouts, records and food log are saved to your account." else "Log in to see your feed, buddies and food log.",
                Ty.small, C.muted,
            )
            Gap(18.dp)
            Field(email, label = "Email", kind = FieldKind.Email, maxLength = 120, imeAction = ImeAction.Next, focusRequester = emailFocus)
            if (signUp) {
                Gap(14.dp)
                Field(username, label = "Username", placeholder = "e.g. maya_lifts", kind = FieldKind.Username, maxLength = 24, imeAction = ImeAction.Next)
            }
            Gap(14.dp)
            Field(
                password, label = "Password", kind = if (signUp) FieldKind.NewPassword else FieldKind.Password,
                maxLength = 128, imeAction = ImeAction.Done, onSubmit = ::submit,
            )
            if (signUp) {
                Gap(8.dp)
                Note("At least 8 characters.")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Note("By signing up you agree to the ")
                    Link("terms", { model.sheet = Sheet.Terms })
                }
            } else {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    Link("Forgot password?", ::forgot)
                }
            }
            ErrorText(error)
            Gap(12.dp)
            Btn(if (signUp) "Sign up" else "Log in", ::submit, Modifier.fillMaxWidth(), busy = busy)
        }
        Gap(18.dp)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Txt(if (signUp) "Already have an account? " else "New to Setmate? ", Ty.small, C.muted)
            Link(if (signUp) "Log in" else "Create an account", { signUp = !signUp; error = "" })
        }
        Gap(24.dp)
        QuoteBlock(model, "auth")
    }
}

@Composable
fun SetupScreen(model: AppModel) {
    val username = rememberTextFieldState()
    var error by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun submit() {
        if (busy) return
        error = ""
        busy = true
        scope.launch {
            try {
                model.finishSetup(username.text.toString())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                error = explain(e)
            } finally {
                busy = false
            }
        }
    }

    AuthColumn {
        Brand("Almost there", "Your sign-up didn’t finish. Choose a username to start using Setmate.")
        Gap(28.dp)
        Block(padding = 20.dp) {
            Field(username, label = "Username", placeholder = "e.g. maya_lifts", kind = FieldKind.Username, maxLength = 24, imeAction = ImeAction.Done, onSubmit = ::submit)
            Gap(8.dp)
            Note("3–24 letters, numbers, dots or underscores. This is how friends find you.")
            ErrorText(error)
            Gap(14.dp)
            Btn("Continue", ::submit, Modifier.fillMaxWidth(), busy = busy)
        }
        Gap(18.dp)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Txt("Wrong account? ", Ty.small, C.muted)
            Link("Log out", { model.logout() })
        }
    }
}

/** True where a physical keyboard is likely (desktop web), so focusing a field won't pop up a phone keyboard. */
internal fun platformHasKeyboard(): Boolean = app.setmate.platform.platform.isWeb && !isTouchDevice()

internal expect fun isTouchDevice(): Boolean
