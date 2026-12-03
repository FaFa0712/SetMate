package app.setmate

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// The palette: purple for actions, green for progress, midnight for dark.
val Violet = Color(0xFF8B5CF6)
val Lavender = Color(0xFFC4B5FD)
val Green = Color(0xFF2F855A)
val Mint = Color(0xFF68D391)
val Midnight = Color(0xFF0B1320)

data class Palette(val bg: Color, val card: Color, val panel: Color, val line: Color, val ink: Color, val mut: Color, val act: Color, val ok: Color, val bad: Color)

val DarkPalette = Palette(Midnight, Color(0xFF121B2D), Color(0xFF18233A), Color(0x1AC4B5FD), Color(0xFFEEF0F7), Color(0xFF98A2B8), Lavender, Mint, Color(0xFFFC8181))
val LightPalette = Palette(Color(0xFFF4F2FA), Color.White, Color(0xFFF0ECFA), Color(0x140B1320), Midnight, Color(0xFF5B6478), Violet, Green, Color(0xFFC53030))

lateinit var P: Palette // set by SetmateTheme

@Composable
fun SetmateTheme(dark: Boolean, content: @Composable () -> Unit) {
    P = if (dark) DarkPalette else LightPalette
    val scheme = if (dark) darkColorScheme(primary = Violet, onPrimary = Color.White, background = P.bg, surface = P.card, onSurface = P.ink, onBackground = P.ink, secondary = Mint)
    else lightColorScheme(primary = Violet, onPrimary = Color.White, background = P.bg, surface = P.card, onSurface = P.ink, onBackground = P.ink, secondary = Green)
    MaterialTheme(colorScheme = scheme, content = content)
}

fun hex(s: String): Color = runCatching { Color(android.graphics.Color.parseColor(s)) }.getOrDefault(Violet)

/** Two sets of thin concentric rings behind everything. */
@Composable
fun RingsBackground(content: @Composable BoxScope.() -> Unit) {
    Box(Modifier.fillMaxSize().background(P.bg)) {
        Canvas(Modifier.fillMaxSize()) {
            val dash = PathEffect.dashPathEffect(floatArrayOf(4f, 18f))
            for (i in 1..6) drawCircle(Violet.copy(alpha = 0.16f), radius = i * 70.dp.toPx(), center = Offset(size.width * 1.02f, 0f),
                style = Stroke(1.5.dp.toPx(), pathEffect = if (i % 2 == 0) dash else null, cap = StrokeCap.Round))
            for (i in 1..5) drawCircle(Mint.copy(alpha = 0.14f), radius = i * 56.dp.toPx(), center = Offset(0f, size.height),
                style = Stroke(1.5.dp.toPx(), pathEffect = if (i % 2 == 0) dash else null, cap = StrokeCap.Round))
        }
        content()
    }
}

/** The logo: three circles around the same centre. */
@Composable
fun Mark(size: Dp = 36.dp) {
    Canvas(Modifier.size(size).clip(CircleShape).background(Violet)) {
        val c = center
        drawCircle(Color.White, radius = this.size.minDimension * 0.4f, center = c, style = Stroke(this.size.minDimension * 0.075f))
        drawCircle(Lavender, radius = this.size.minDimension * 0.24f, center = c, style = Stroke(this.size.minDimension * 0.075f))
        drawCircle(Mint, radius = this.size.minDimension * 0.09f, center = c)
    }
}

/** Progress rings around one centre: each value is 0..1 with its colour, outermost first. */
@Composable
fun ConcentricRings(values: List<Pair<Float, Color>>, size: Dp, center: @Composable () -> Unit) {
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val w = this.size.minDimension * 0.065f
            values.forEachIndexed { i, (v, col) ->
                val r = this.size.minDimension / 2 - w / 2 - i * w * 1.45f
                val tl = Offset(this.center.x - r, this.center.y - r)
                drawArc(P.panel, 0f, 360f, false, tl, Size(r * 2, r * 2), style = Stroke(w))
                drawArc(col, -90f, 360f * v.coerceIn(0f, 1f), false, tl, Size(r * 2, r * 2), style = Stroke(w, cap = StrokeCap.Round))
            }
        }
        center()
    }
}

// ---- Small building blocks ----
@Composable
fun Card(modifier: Modifier = Modifier, padding: Dp = 16.dp, content: @Composable () -> Unit) {
    Column(modifier.fillMaxWidth().padding(bottom = 12.dp).clip(RoundedCornerShape(26.dp)).background(P.card)
        .border(1.dp, P.line, RoundedCornerShape(26.dp)).padding(padding)) { content() }
}

@Composable
fun PillButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, danger: Boolean = false, onClick: () -> Unit) {
    Button(onClick, modifier, enabled = enabled, shape = CircleShape,
        colors = ButtonDefaults.buttonColors(containerColor = if (danger) P.bad else Violet, contentColor = Color.White),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp)) { Text(text, fontWeight = FontWeight.SemiBold) }
}

@Composable
fun GhostButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    OutlinedButton(onClick, modifier, shape = CircleShape, contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
        Text(text, color = P.act, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
    }
}

/** A pill you can tap to choose; filled when chosen. */
@Composable
fun Chip(text: String, on: Boolean = false, color: Color = Violet, onClick: (() -> Unit)? = null) {
    Box(Modifier.padding(end = 6.dp, bottom = 6.dp).clip(CircleShape)
        .background(if (on) color else P.panel)
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
        .padding(horizontal = 14.dp, vertical = 7.dp)) {
        Text(text, color = if (on) Color.White else P.ink, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun Field(value: String, onChange: (String) -> Unit, label: String, modifier: Modifier = Modifier, password: Boolean = false, number: Boolean = false, singleLine: Boolean = true) {
    OutlinedTextField(value, onChange, modifier.fillMaxWidth().padding(bottom = 8.dp), label = { Text(label) }, singleLine = singleLine,
        shape = RoundedCornerShape(16.dp),
        visualTransformation = if (password) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = when { password -> KeyboardType.Password; number -> KeyboardType.Decimal; else -> KeyboardType.Text }),
        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Violet, unfocusedBorderColor = P.line, focusedContainerColor = P.card, unfocusedContainerColor = P.card))
}

@Composable
fun Avatar(name: String, color: Color, size: Dp = 40.dp) {
    // a ring around the avatar, sharing its centre
    Box(Modifier.size(size + 6.dp).border(2.dp, Violet, CircleShape).padding(3.dp).clip(CircleShape).background(color), contentAlignment = Alignment.Center) {
        Text(name.trimStart('@').take(1).uppercase().ifEmpty { "?" }, color = Color.White, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun Label(text: String) = Text(text.uppercase(), color = P.mut, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.3.sp,
    modifier = Modifier.padding(start = 4.dp, top = 18.dp, bottom = 8.dp))

@Composable
fun Hint(text: String, modifier: Modifier = Modifier) = Text(text, color = P.mut, fontSize = 13.sp, modifier = modifier)

@Composable
fun SegTabs(items: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(bottom = 12.dp).clip(CircleShape).background(P.card).border(1.dp, P.line, CircleShape).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        items.forEachIndexed { i, t ->
            Box(Modifier.weight(1f).clip(CircleShape).background(if (i == selected) Violet else Color.Transparent).clickable { onSelect(i) }.padding(vertical = 9.dp),
                contentAlignment = Alignment.Center) {
                Text(t, color = if (i == selected) Color.White else P.mut, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            }
        }
    }
}
