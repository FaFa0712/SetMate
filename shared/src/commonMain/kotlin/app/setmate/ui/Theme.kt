package app.setmate.ui

import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.HoverInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

// "Iron and plates": chalk-grey floors, iron ink, and the four bumper-plate
// colours (red 25, blue 20, yellow 15, green 10) used only where they mean
// something: plates on the barbell, food rings, the one primary action.

@Immutable
class Palette(
    val dark: Boolean,
    val bg: Color,
    val surface: Color,
    val raised: Color,
    val ink: Color,
    val muted: Color,
    val faint: Color,
    val line: Color,
    val red: Color,
    val blue: Color,
    val yellow: Color,
    val green: Color,
    /** Text on yellow plates and buttons. */
    val iron: Color,
    /** Barbell steel. */
    val steel: Color,
    /** Destructive actions (readable as text and as a fill with white text). */
    val danger: Color,
    val scrim: Color,
) {
    val plates get() = listOf(red, blue, yellow, green)
}

val LightPalette = Palette(
    dark = false,
    bg = Color(0xFFEEEFEC),
    surface = Color(0xFFFFFFFF),
    raised = Color(0xFFF6F7F5),
    ink = Color(0xFF17191C),
    muted = Color(0xFF5E646D),
    faint = Color(0xFF8C929A),
    line = Color(0x1C17191C),
    red = Color(0xFFE0352B),
    blue = Color(0xFF2E62DE),
    yellow = Color(0xFFF5C400),
    green = Color(0xFF23965A),
    iron = Color(0xFF17191C),
    steel = Color(0xFFAEB3B9),
    danger = Color(0xFFC42B22),
    scrim = Color(0x8017191C),
)

val DarkPalette = Palette(
    dark = true,
    bg = Color(0xFF18191B),
    surface = Color(0xFF212326),
    raised = Color(0xFF2A2D31),
    ink = Color(0xFFEEEEEA),
    muted = Color(0xFFA2A7AE),
    faint = Color(0xFF6F757D),
    line = Color(0x17FFFFFF),
    red = Color(0xFFF0574C),
    blue = Color(0xFF5A86F0),
    yellow = Color(0xFFF7CD2A),
    green = Color(0xFF3DB874),
    iron = Color(0xFF17191C),
    steel = Color(0xFF5F656C),
    danger = Color(0xFFE5483D),
    scrim = Color(0xA0000000),
)

/** Avatar colours. Stored cards keep their old colour code; it is mapped here. */
private val AVATARS = listOf(
    Color(0xFF8A3F8F), // plum
    Color(0xFF1E8550), // green
    Color(0xFFC8342A), // red
    Color(0xFF2C5BCB), // blue
    Color(0xFFF5C400), // yellow (iron text)
    Color(0xFF0F7C78), // teal
    Color(0xFF3A3F46), // iron
)
private val STORED = listOf("#8b5cf6", "#2f855a", "#e0527a", "#3b82c4", "#e08a1e", "#1f9d8a", "#7c3aed")

fun avatarColor(stored: String, seed: String): Color {
    val i = STORED.indexOf(stored.lowercase())
    if (i > -1) return AVATARS[i]
    var h = 7L
    for (ch in seed) h = (h * 31 + ch.code) and 0xFFFFFFFFL
    return AVATARS[(h % AVATARS.size).toInt()]
}

fun onAvatar(c: Color): Color = if (c == AVATARS[4]) Color(0xFF17191C) else Color.White

@Immutable
class Type(
    val display: TextStyle,
    val title: TextStyle,
    val heading: TextStyle,
    val body: TextStyle,
    val bodyStrong: TextStyle,
    val label: TextStyle,
    val small: TextStyle,
    val tiny: TextStyle,
    val number: TextStyle,
    val button: TextStyle,
)

private fun type(body: FontFamily, wide: FontFamily) = Type(
    display = TextStyle(fontFamily = wide, fontWeight = FontWeight.ExtraBold, fontSize = 30.sp, lineHeight = 34.sp, letterSpacing = (-0.01).em),
    title = TextStyle(fontFamily = wide, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 28.sp),
    heading = TextStyle(fontFamily = wide, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
    body = TextStyle(fontFamily = body, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp),
    bodyStrong = TextStyle(fontFamily = body, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
    label = TextStyle(fontFamily = body, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp),
    small = TextStyle(fontFamily = body, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    tiny = TextStyle(fontFamily = body, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp),
    number = TextStyle(fontFamily = wide, fontWeight = FontWeight.Bold, fontSize = 16.sp, lineHeight = 20.sp, fontFeatureSettings = "tnum"),
    button = TextStyle(fontFamily = body, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 20.sp),
)

val LocalPalette = staticCompositionLocalOf { LightPalette }
val LocalType = staticCompositionLocalOf { type(FontFamily.Default, FontFamily.Default) }
val LocalReducedMotion = staticCompositionLocalOf { false }

/** Short access to the theme: C.ink, Ty.body ... */
val C: Palette @Composable get() = LocalPalette.current
val Ty: Type @Composable get() = LocalType.current

/**
 * Archivo regular, medium, semibold, bold, then Archivo Expanded semibold, bold,
 * extrabold. Null until all are ready (the web loads them over the network).
 */
@Composable
internal expect fun loadFonts(): List<Font>?

@Composable
fun rememberSetmateType(): Type? {
    val f = loadFonts() ?: return null
    return type(FontFamily(f[0], f[1], f[2], f[3]), FontFamily(f[4], f[5], f[6]))
}

@Composable
fun SetmateTheme(palette: Palette, type: Type, reducedMotion: Boolean, content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalPalette provides palette,
        LocalType provides type,
        LocalReducedMotion provides reducedMotion,
        LocalIndication provides PressFeedback,
        LocalTextSelectionColors provides TextSelectionColors(handleColor = palette.ink, backgroundColor = palette.yellow.copy(alpha = 0.45f)),
        content = content,
    )
}

// ---- Press, hover and keyboard-focus feedback for everything tappable ----
private object PressFeedback : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = PressNode(interactionSource)
    override fun hashCode() = 7
    override fun equals(other: Any?) = other === this
}

private class PressNode(private val source: InteractionSource) : Modifier.Node(), DrawModifierNode, CompositionLocalConsumerModifierNode {
    private var pressed = 0
    private var hovered = 0
    private var focused = 0

    override fun onAttach() {
        coroutineScope.launch {
            source.interactions.collect { i ->
                when (i) {
                    is PressInteraction.Press -> pressed++
                    is PressInteraction.Release, is PressInteraction.Cancel -> pressed = (pressed - 1).coerceAtLeast(0)
                    is HoverInteraction.Enter -> hovered++
                    is HoverInteraction.Exit -> hovered = (hovered - 1).coerceAtLeast(0)
                    is FocusInteraction.Focus -> focused++
                    is FocusInteraction.Unfocus -> focused = (focused - 1).coerceAtLeast(0)
                }
                invalidateDraw()
            }
        }
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        val p = currentValueOf(LocalPalette)
        when {
            pressed > 0 -> drawRect(p.ink.copy(alpha = if (p.dark) 0.14f else 0.09f))
            hovered > 0 -> drawRect(p.ink.copy(alpha = 0.05f))
        }
        if (focused > 0) {
            val w = 2.dp.toPx()
            drawRect(p.ink, topLeft = Offset(w / 2, w / 2), size = Size(size.width - w, size.height - w), style = Stroke(w))
        }
    }
}
