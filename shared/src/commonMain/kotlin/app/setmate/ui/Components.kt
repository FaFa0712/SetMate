package app.setmate.ui

import app.setmate.quietly
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicSecureTextField
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.TextFieldDecorator
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.maxLengthTrim
import androidx.compose.foundation.text.input.then
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.vector.ImageVector
import app.setmate.platform.platform
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.io.encoding.Base64
import kotlin.math.max
import kotlin.math.min

// ---- Basics ----
fun Modifier.tap(enabled: Boolean = true, role: Role? = Role.Button, label: String? = null, onClick: () -> Unit): Modifier =
    this.pointerHoverIcon(if (enabled) PointerIcon.Hand else PointerIcon.Default)
        .clickable(enabled = enabled, onClickLabel = label, role = role, onClick = onClick)

@Composable
fun Txt(
    text: String,
    style: TextStyle = Ty.body,
    color: Color = C.ink,
    modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE,
    align: TextAlign = TextAlign.Unspecified,
) {
    BasicText(text, modifier, style.copy(color = color, textAlign = align), overflow = TextOverflow.Ellipsis, maxLines = maxLines)
}

@Composable
fun Txt(text: AnnotatedString, style: TextStyle = Ty.body, color: Color = C.ink, modifier: Modifier = Modifier, maxLines: Int = Int.MAX_VALUE) {
    BasicText(text, modifier, style.copy(color = color), overflow = TextOverflow.Ellipsis, maxLines = maxLines)
}

@Composable
fun Gap(h: Dp) = Spacer(Modifier.height(h))

@Composable
fun HGap(w: Dp) = Spacer(Modifier.width(w))

/** A quiet note or an empty state. */
@Composable
fun Note(text: String, modifier: Modifier = Modifier, align: TextAlign = TextAlign.Unspecified) {
    Txt(text, Ty.small, C.muted, modifier.padding(horizontal = 2.dp), align = align)
}

@Composable
fun ErrorText(text: String) {
    if (text.isNotEmpty()) Txt(text, Ty.label, C.danger, Modifier.padding(top = 10.dp).semantics { contentDescription = text })
}

// ---- Surfaces and headings ----
@Composable
fun Block(modifier: Modifier = Modifier, padding: Dp = 16.dp, color: Color = C.surface, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(color).padding(padding), content = content)
}

@Composable
fun Heading(text: String, modifier: Modifier = Modifier, top: Dp = 28.dp, action: (@Composable () -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(top = top, bottom = 10.dp).defaultMinSize(minHeight = 32.dp), verticalAlignment = Alignment.CenterVertically) {
        Txt(text, Ty.heading, C.ink, Modifier.weight(1f).semantics { heading() })
        action?.invoke()
    }
}

/** An empty state that says what to do next. */
@Composable
fun Invite(title: String, text: String, action: String? = null, onAction: () -> Unit = {}) {
    Block(padding = 20.dp) {
        Txt(title, Ty.heading)
        Gap(6.dp)
        Txt(text, Ty.small, C.muted)
        if (action != null) {
            Gap(16.dp)
            Btn(action, onAction)
        }
    }
}

@Composable
fun Placeholder(height: Dp = 180.dp) {
    val alpha = if (LocalReducedMotion.current) 0.7f else {
        val t = rememberInfiniteTransition()
        t.animateFloat(0.45f, 0.9f, infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Reverse)).value
    }
    Block(Modifier.height(height).semantics { contentDescription = "Loading" }) {
        Box(Modifier.alpha(alpha).fillMaxWidth(0.45f).height(14.dp).clip(CircleShape).background(C.raised))
        Gap(14.dp)
        Box(Modifier.alpha(alpha).fillMaxWidth(0.8f).height(22.dp).clip(CircleShape).background(C.raised))
        Gap(18.dp)
        repeat(3) {
            Box(Modifier.alpha(alpha).fillMaxWidth(0.65f).height(12.dp).clip(CircleShape).background(C.raised))
            Gap(10.dp)
        }
    }
}

// ---- Buttons ----
enum class BtnKind { Primary, Secondary, Danger, Quiet, Ink }

@Composable
fun Btn(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: BtnKind = BtnKind.Primary,
    enabled: Boolean = true,
    busy: Boolean = false,
    icon: ImageVector? = null,
    small: Boolean = false,
) {
    val bg: Color
    val fg: Color
    when (kind) {
        BtnKind.Primary -> { bg = Color.Transparent; fg = C.onAccent }
        BtnKind.Secondary -> { bg = C.ink.copy(alpha = 0.07f); fg = C.ink }
        BtnKind.Danger -> { bg = C.danger; fg = Color.White }
        BtnKind.Quiet -> { bg = Color.Transparent; fg = C.ink }
        BtnKind.Ink -> { bg = C.ink; fg = C.bg }
    }
    val shape = RoundedCornerShape(if (small) 12.dp else 14.dp)
    Row(
        modifier
            .alpha(if (!enabled) 0.45f else if (busy) 0.7f else 1f)
            .defaultMinSize(minHeight = if (small) 38.dp else 52.dp)
            .clip(shape)
            .then(if (kind == BtnKind.Primary) Modifier.background(C.brandBrush) else Modifier.background(bg))
            .tap(enabled = enabled && !busy, onClick = onClick)
            .padding(horizontal = if (small) 14.dp else 20.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, tint = fg, size = if (small) 18.dp else 20.dp)
            HGap(8.dp)
        }
        Txt(text, if (small) Ty.button.copy(fontSize = 15.sp) else Ty.button, fg, maxLines = 1)
    }
}

@Composable
fun IconBtn(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = C.ink,
    bg: Color = Color.Transparent,
    size: Dp = 44.dp,
    iconSize: Dp = 22.dp,
    enabled: Boolean = true,
) {
    Box(
        modifier.alpha(if (enabled) 1f else 0.35f).size(size).clip(CircleShape).background(bg)
            .tap(enabled = enabled, label = label, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { Icon(icon, tint = tint, size = iconSize) }
}

/** A small round red count, e.g. on the Buddies tab. */
@Composable
fun CountBadge(n: Int, modifier: Modifier = Modifier) {
    Box(
        modifier.defaultMinSize(18.dp, 18.dp).clip(CircleShape).background(C.danger).padding(horizontal = 5.dp),
        contentAlignment = Alignment.Center,
    ) { Txt(if (n > 9) "9+" else "$n", Ty.number.copy(fontSize = 11.sp, lineHeight = 14.sp), Color.White) }
}

// ---- Text fields ----
enum class FieldKind { Text, Email, Password, NewPassword, Number, Decimal, Username, Search }

private class Digits(private val decimal: Boolean) : InputTransformation {
    override fun TextFieldBuffer.transformInput() {
        if (decimal) {
            val s = asCharSequence().toString()
            val i = s.indexOf(',')
            if (i > -1) replace(i, i + 1, ".")
        }
        var dots = 0
        for (c in asCharSequence()) {
            if (c.isDigit()) continue
            if (decimal && c == '.' && ++dots == 1) continue
            revertAllChanges()
            return
        }
    }
}

private object NoSpaces : InputTransformation {
    override fun TextFieldBuffer.transformInput() {
        if (asCharSequence().any { it.isWhitespace() }) revertAllChanges()
    }
}

@Composable
fun Field(
    state: TextFieldState,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String = "",
    kind: FieldKind = FieldKind.Text,
    maxLength: Int = 200,
    lines: Int = 1,
    imeAction: ImeAction = ImeAction.Default,
    onSubmit: (() -> Unit)? = null,
    suffix: String? = null,
    leading: ImageVector? = null,
    enabled: Boolean = true,
    focusRequester: FocusRequester? = null,
    textStyle: TextStyle? = null,
    fill: Color? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val style = (textStyle ?: Ty.body).copy(color = C.ink)
    val input = remember(kind, maxLength) {
        val base = InputTransformation.maxLengthTrim(maxLength)
        when (kind) {
            FieldKind.Number -> base.then(Digits(false))
            FieldKind.Decimal -> base.then(Digits(true))
            FieldKind.Email, FieldKind.Username -> base.then(NoSpaces)
            else -> base
        }
    }
    val keyboard = KeyboardOptions(
        capitalization = if (kind == FieldKind.Text) KeyboardCapitalization.Sentences else KeyboardCapitalization.None,
        autoCorrectEnabled = kind == FieldKind.Text,
        keyboardType = when (kind) {
            FieldKind.Email -> KeyboardType.Email
            FieldKind.Password, FieldKind.NewPassword -> KeyboardType.Password
            FieldKind.Number -> KeyboardType.Number
            FieldKind.Decimal -> KeyboardType.Decimal
            else -> KeyboardType.Text
        },
        imeAction = imeAction,
    )
    val action = onSubmit?.let { s -> KeyboardActionHandler { s() } }
    val shape = RoundedCornerShape(14.dp)
    val multi = lines > 1
    val fieldFill = fill ?: C.raised
    val border = if (focused) C.ink else C.line
    val borderWidth = if (focused) 2.dp else 1.dp
    val placeholderColor = C.faint
    val muted = C.muted
    val labelStyle = Ty.label
    val decorator = TextFieldDecorator { inner ->
        Row(
            Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(shape).background(fieldFill).border(borderWidth, border, shape)
                .padding(horizontal = 14.dp, vertical = if (multi) 13.dp else 0.dp),
            verticalAlignment = if (multi) Alignment.Top else Alignment.CenterVertically,
        ) {
            if (leading != null) {
                Icon(leading, tint = muted, size = 20.dp)
                HGap(10.dp)
            }
            Box(Modifier.weight(1f).padding(vertical = if (multi) 0.dp else 14.dp)) {
                if (state.text.isEmpty() && placeholder.isNotEmpty()) {
                    BasicText(placeholder, style = style.copy(color = placeholderColor), maxLines = if (multi) lines else 1, overflow = TextOverflow.Ellipsis)
                }
                inner()
            }
            if (suffix != null) {
                HGap(8.dp)
                BasicText(suffix, style = labelStyle.copy(color = muted))
            }
        }
    }
    Column(modifier) {
        if (label != null) Txt(label, Ty.label, C.muted, Modifier.padding(start = 2.dp, bottom = 6.dp))
        val fm = Modifier.fillMaxWidth()
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .semantics { if (label != null) contentDescription = label }
        if (kind == FieldKind.Password || kind == FieldKind.NewPassword) {
            BasicSecureTextField(
                state = state,
                modifier = fm,
                enabled = enabled,
                inputTransformation = input,
                textStyle = style,
                keyboardOptions = keyboard,
                onKeyboardAction = action,
                interactionSource = interaction,
                cursorBrush = SolidColor(C.ink),
                decorator = decorator,
            )
        } else {
            BasicTextField(
                state = state,
                modifier = fm,
                enabled = enabled,
                inputTransformation = input,
                textStyle = style,
                keyboardOptions = keyboard,
                onKeyboardAction = action,
                lineLimits = if (multi) TextFieldLineLimits.MultiLine(lines, max(lines, 10)) else TextFieldLineLimits.SingleLine,
                interactionSource = interaction,
                cursorBrush = SolidColor(C.ink),
                decorator = decorator,
            )
        }
    }
}

@Composable
fun AutoFocus(requester: FocusRequester, enabled: Boolean = true) {
    LaunchedEffect(requester) { if (enabled) quietly { requester.requestFocus() } }
}

// ---- Choices ----
@Composable
fun Chip(
    text: String,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
    onRemove: (() -> Unit)? = null,
    removeLabel: String = "Remove $text",
) {
    val bg = if (selected) C.ink else C.ink.copy(alpha = 0.07f)
    val fg = if (selected) C.bg else C.ink
    Row(
        modifier.defaultMinSize(minHeight = 38.dp).clip(CircleShape).background(bg)
            .then(if (onClick != null) Modifier.tap(onClick = onClick).semantics { this.selected = selected } else Modifier)
            .padding(start = 14.dp, end = if (onRemove != null) 4.dp else 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Txt(text, Ty.label, fg, maxLines = 1)
        if (onRemove != null) {
            HGap(2.dp)
            IconBtn(Icons.Close, removeLabel, onRemove, tint = fg, size = 32.dp, iconSize = 14.dp)
        }
    }
}

@Composable
fun <K> Segmented(
    options: List<Pair<K, String>>,
    selected: K,
    onSelect: (K) -> Unit,
    modifier: Modifier = Modifier,
    badges: Map<K, Int> = emptyMap(),
) {
    Row(modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(C.ink.copy(alpha = 0.07f)).padding(4.dp)) {
        options.forEach { (k, label) ->
            val on = k == selected
            Row(
                Modifier.weight(1f).defaultMinSize(minHeight = 40.dp).clip(RoundedCornerShape(12.dp))
                    // dark mode: the chosen segment is lighter than the track, not darker
                    .background(if (!on) Color.Transparent else if (C.dark) C.ink.copy(alpha = 0.16f) else C.surface)
                    .tap(role = Role.Tab) { onSelect(k) }
                    .semantics { this.selected = on }
                    .padding(horizontal = 6.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Txt(label, if (on) Ty.bodyStrong.copy(fontSize = 15.sp) else Ty.label.copy(fontSize = 15.sp), if (on) C.ink else C.muted, maxLines = 1)
                val n = badges[k] ?: 0
                if (n > 0) {
                    HGap(6.dp)
                    CountBadge(n)
                }
            }
        }
    }
}

@Composable
fun Stepper(value: Int, onChange: (Int) -> Unit, min: Int, max: Int, what: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconBtn(Icons.Minus, "Fewer $what", { onChange(value - 1) }, bg = C.ink.copy(alpha = 0.07f), enabled = value > min)
        Txt("$value", Ty.number.copy(fontSize = 24.sp, lineHeight = 28.sp), C.ink, Modifier.widthIn(min = 52.dp), align = TextAlign.Center)
        IconBtn(Icons.Plus, "More $what", { onChange(value + 1) }, bg = C.ink.copy(alpha = 0.07f), enabled = value < max)
    }
}

@Composable
fun CheckRow(checked: Boolean, onChange: (Boolean) -> Unit, label: String, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Row(
        modifier.fillMaxWidth().alpha(if (enabled) 1f else 0.5f).clip(RoundedCornerShape(12.dp))
            .pointerHoverIcon(if (enabled) PointerIcon.Hand else PointerIcon.Default)
            .toggleable(checked, enabled = enabled, role = Role.Checkbox, onValueChange = onChange)
            .padding(vertical = 10.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val box = RoundedCornerShape(7.dp)
        Box(
            Modifier.size(24.dp).clip(box).background(if (checked) C.ink else Color.Transparent).border(2.dp, if (checked) C.ink else C.muted, box),
            contentAlignment = Alignment.Center,
        ) { if (checked) Icon(Icons.Check, tint = C.bg, size = 16.dp) }
        HGap(12.dp)
        Txt(label, Ty.body, C.ink, Modifier.weight(1f))
    }
}

/** Grade 1-10 as a row of ten small plates. */
@Composable
fun GradePicker(value: Int, onChange: (Int) -> Unit) {
    Column {
        Row(verticalAlignment = Alignment.Bottom) {
            Txt("Grade your day", Ty.label, C.muted, Modifier.weight(1f))
            Txt("$value", Ty.number.copy(fontSize = 22.sp, lineHeight = 26.sp))
            Txt("/10", Ty.label, C.muted, Modifier.padding(start = 2.dp, bottom = 2.dp))
        }
        Gap(8.dp)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            for (i in 1..10) {
                Box(
                    Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(6.dp))
                        .background(if (i <= value) C.ink else C.ink.copy(alpha = 0.08f))
                        .tap(label = "Grade $i of 10") { onChange(i) }
                        .semantics { selected = i == value; contentDescription = "$i" },
                )
            }
        }
    }
}

@Composable
fun GradeBadge(g: Int, modifier: Modifier = Modifier) {
    Row(modifier.clip(CircleShape).background(C.ink).padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.Bottom) {
        Txt("$g", Ty.number.copy(fontSize = 14.sp, lineHeight = 18.sp), C.bg)
        Txt("/10", Ty.tiny, C.bg.copy(alpha = 0.75f), Modifier.padding(start = 1.dp))
    }
}

// ---- People ----
@Composable
fun Avatar(name: String, stored: String, seed: String, size: Dp = 40.dp) {
    val bg = avatarColor(stored, seed)
    val fg = onAvatar(bg)
    val clean = name.trim().removePrefix("@")
    val initial = when {
        clean.isEmpty() -> "S"
        clean[0].isHighSurrogate() && clean.length > 1 -> clean.take(2)
        else -> clean.take(1).uppercase()
    }
    Box(
        Modifier.size(size).clearAndSetSemantics {}.drawBehind {
            drawCircle(bg)
            drawCircle(fg.copy(alpha = 0.22f), radius = this.size.minDimension / 2 * 0.8f, style = Stroke(1.2.dp.toPx()))
        },
        contentAlignment = Alignment.Center,
    ) { Txt(initial, Ty.number.copy(fontSize = (size.value * 0.38f).sp, lineHeight = (size.value * 0.42f).sp), fg, maxLines = 1) }
}

/** The Setmate mark: a bumper plate seen head-on, in the violet-to-green gradient. */
@Composable
fun PlateLogo(size: Dp, modifier: Modifier = Modifier) {
    val brand = C.brandRound
    Canvas(modifier.size(size).clearAndSetSemantics {}) {
        val r = this.size.minDimension / 2
        drawCircle(brand, r)
        drawCircle(Color.Black.copy(alpha = 0.22f), r * 0.855f, style = Stroke(r * 0.05f))
        drawCircle(Color(0xFFE4E6E1), r * 0.355f)
        drawCircle(Color(0xFF17191C), r * 0.18f)
    }
}

// ---- The barbell: gym days in the last 7 days against your weekly minimum ----
@Composable
fun Barbell(days: Int, min: Int, modifier: Modifier = Modifier, height: Dp = 72.dp) {
    val filled = days.coerceIn(0, 7)
    val slots = max(min, filled).coerceIn(1, 7)
    val still = LocalReducedMotion.current
    val progress = remember { Animatable(if (still) filled.toFloat() else 0f) }
    LaunchedEffect(filled) {
        if (still || progress.value > filled) progress.snapTo(filled.toFloat())
        else progress.animateTo(filled.toFloat(), tween(durationMillis = 240 * max(1, filled - progress.value.toInt()), easing = FastOutSlowInEasing))
    }
    val steel = C.steel
    val plates = C.plates(slots)
    val slotColor = C.faint
    val p = progress.value
    Canvas(modifier.fillMaxWidth().height(height).semantics { contentDescription = "$days of $min gym ${if (min == 1) "day" else "days"} in the last 7 days" }) {
        val w = size.width
        val h = size.height
        val cy = h / 2
        val plateW = h * 0.16f
        val gap = h * 0.035f
        val plateH = h * 0.92f
        val capW = h * 0.12f
        val collarW = h * 0.09f
        val half = w / 2
        val outer = half - capW // where the last plate may end
        val stack = slots * (plateW + gap)
        val start = (outer - stack).coerceAtLeast(collarW + h * 0.3f)
        // bar: handle, collars, sleeves
        drawRoundRect(steel, Offset(half - outer - capW, cy - h * 0.035f), Size((outer + capW) * 2, h * 0.07f), CornerRadius(h * 0.035f))
        for (side in listOf(-1f, 1f)) {
            val cx = { d: Float -> half + side * d }
            val collarX = cx(start - collarW / 2)
            drawRoundRect(steel, Offset(collarX - collarW / 2, cy - h * 0.13f), Size(collarW, h * 0.26f), CornerRadius(h * 0.03f))
            val capX = cx(outer + capW / 2)
            drawRoundRect(steel, Offset(capX - capW / 2, cy - h * 0.06f), Size(capW, h * 0.12f), CornerRadius(h * 0.03f))
            for (i in 0 until slots) {
                val d = start + gap / 2 + i * (plateW + gap) + plateW / 2
                val shown = (p - i).coerceIn(0f, 1f)
                if (i < filled && shown > 0f) {
                    // slides in from the end of the sleeve
                    val from = outer + plateW
                    val x = cx(d + (from - d) * (1f - shown))
                    drawRoundRect(
                        plates[i].copy(alpha = shown),
                        Offset(x - plateW / 2, cy - plateH / 2), Size(plateW, plateH), CornerRadius(plateW * 0.3f),
                    )
                }
                if (i >= filled || shown < 1f) {
                    val x = cx(d)
                    val inset = 1.dp.toPx()
                    drawRoundRect(
                        slotColor.copy(alpha = if (i < filled) 0.25f * (1f - shown) else 0.55f),
                        Offset(x - plateW / 2 + inset, cy - plateH / 2 + inset), Size(plateW - 2 * inset, plateH - 2 * inset),
                        CornerRadius(plateW * 0.3f),
                        style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())), cap = StrokeCap.Round),
                    )
                }
            }
        }
    }
}

// ---- Food rings: calories, protein, carbs, fat around one centre ----
class Ring(val value: Double, val max: Int, val color: Color)

@Composable
fun Rings(rings: List<Ring>, modifier: Modifier = Modifier, description: String) {
    val track = C.ink.copy(alpha = 0.08f)
    val still = LocalReducedMotion.current
    val shown = rings.map { r ->
        val target = if (r.max > 0) min(1.0, r.value / r.max).toFloat() else 0f
        if (still) target else animateFloatAsState(target, tween(600, easing = FastOutSlowInEasing)).value
    }
    Canvas(modifier.aspectRatio(1f).semantics { contentDescription = description }) {
        val s = size.minDimension / 100f
        // thin rings close together, so a number fits in the middle
        rings.forEachIndexed { i, r ->
            val radius = (46f - i * 8f) * s
            val stroke = Stroke(6f * s, cap = StrokeCap.Round)
            val tl = Offset(center.x - radius, center.y - radius)
            val sz = Size(radius * 2, radius * 2)
            drawArc(track, 0f, 360f, false, tl, sz, style = stroke)
            if (shown[i] > 0f) drawArc(r.color, -90f, 360f * shown[i], false, tl, sz, style = stroke)
        }
    }
}

// ---- Photos stored as JPEG data URLs ----
private val imageCache = LinkedHashMap<String, ImageBitmap>()

private fun decodeDataUrl(url: String): ImageBitmap? {
    val comma = url.indexOf(',')
    if (comma < 0) return null
    val bytes = runCatching { Base64.decode(url.substring(comma + 1)) }.getOrNull() ?: return null
    return platform.decodeImage(bytes)
}

private fun cacheKey(url: String) = "${url.length}:${url.hashCode()}:${url.takeLast(24)}"

@Composable
fun DataImage(url: String, description: String, modifier: Modifier = Modifier, keepShape: Boolean = true) {
    val key = cacheKey(url)
    val bmp by produceState(imageCache[key], key) {
        if (value == null) {
            val b = withContext(Dispatchers.Default) { decodeDataUrl(url) }
            if (b != null) {
                imageCache[key] = b
                while (imageCache.size > 48) imageCache.remove(imageCache.keys.first())
            }
            value = b
        }
    }
    val b = bmp
    val ratio = if (b != null && b.height > 0) (b.width.toFloat() / b.height).coerceIn(0.7f, 1.6f) else 4f / 3f
    val shaped = if (keepShape) modifier.aspectRatio(ratio) else modifier
    if (b != null) {
        Image(b, description, shaped.clip(RoundedCornerShape(16.dp)), contentScale = ContentScale.Crop)
    } else {
        Box(shaped.clip(RoundedCornerShape(16.dp)).background(C.raised).semantics { contentDescription = description })
    }
}

// ---- Sheets ----
/**
 * A bottom sheet's frame. [tall] sheets take the full height from the start, so a
 * list that grows or shrinks as you type doesn't make the sheet (and the field
 * you're typing in) jump.
 */
@Composable
fun SheetFrame(title: String, onClose: () -> Unit, tall: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    Column(if (tall) Modifier.fillMaxWidth().fillMaxHeight() else Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().padding(top = 10.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.size(40.dp, 5.dp).clip(CircleShape).background(C.line))
        }
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 6.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Txt(title, Ty.title, C.ink, Modifier.weight(1f).semantics { heading() })
            IconBtn(Icons.Close, "Close", onClose)
        }
        Column(Modifier.weight(1f, fill = tall).verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 28.dp)) {
            content()
        }
    }
}

/** An inline text link. */
@Composable
fun Link(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = C.ink) {
    Txt(
        text,
        Ty.small.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold, textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline),
        color,
        modifier.clip(RoundedCornerShape(6.dp)).tap(role = Role.Button, onClick = onClick).padding(vertical = 8.dp, horizontal = 2.dp),
        maxLines = 1,
    )
}
