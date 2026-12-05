package app.setmate

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.key as keyOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.setmate.platform.BackHandler
import app.setmate.platform.platform
import app.setmate.ui.AuthScreen
import app.setmate.ui.Btn
import app.setmate.ui.BtnKind
import app.setmate.ui.BuddiesScreen
import app.setmate.ui.C
import app.setmate.ui.CountBadge
import app.setmate.ui.DarkPalette
import app.setmate.ui.FeedScreen
import app.setmate.ui.FoodScreen
import app.setmate.ui.Gap
import app.setmate.ui.HGap
import app.setmate.ui.Icon
import app.setmate.ui.Icons
import app.setmate.ui.LightPalette
import app.setmate.ui.Note
import app.setmate.ui.PlateLogo
import app.setmate.ui.ProfileScreen
import app.setmate.ui.SetmateTheme
import app.setmate.ui.SetupScreen
import app.setmate.ui.SheetContent
import app.setmate.ui.Txt
import app.setmate.ui.Ty
import app.setmate.ui.rememberSetmateType
import app.setmate.ui.tap

/** Setmate, for Android and the web. [onReady] runs once the first screen can be drawn. */
@Composable
fun App(onReady: () -> Unit = {}) {
    val scope = rememberCoroutineScope()
    val model = remember { AppModel(scope) }
    LaunchedEffect(Unit) { model.start() }
    val systemDark = isSystemInDarkTheme()
    val dark = when (model.themePref) {
        "dark" -> true
        "light" -> false
        else -> systemDark
    }
    LaunchedEffect(dark) { platform.setChromeDark(dark) }
    val type = rememberSetmateType() ?: return
    LaunchedEffect(Unit) { onReady() }
    val reduced = remember { platform.reducedMotion() }
    SetmateTheme(if (dark) DarkPalette else LightPalette, type, reduced) {
        Box(Modifier.fillMaxSize().background(C.bg)) {
            when (model.phase) {
                Phase.Starting -> Splash()
                Phase.LoadFailed -> LoadFailed(model)
                Phase.SignedOut -> AuthScreen(model)
                Phase.Setup -> SetupScreen(model)
                Phase.Ready -> Main(model)
            }
            SheetHost(model)
            ToastHost(model)
        }
    }
}

@Composable
private fun Splash() {
    Box(Modifier.fillMaxSize().semantics { contentDescription = "Loading Setmate" }, contentAlignment = Alignment.Center) {
        PlateLogo(64.dp)
    }
}

@Composable
private fun LoadFailed(model: AppModel) {
    Column(
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        PlateLogo(56.dp)
        Gap(20.dp)
        Txt("Couldn’t open your account", Ty.title, align = TextAlign.Center)
        Gap(8.dp)
        Txt(model.loadError, Ty.body, C.muted, align = TextAlign.Center)
        Gap(24.dp)
        Btn("Try again", { model.retryLoad() }, Modifier.widthIn(min = 220.dp))
        Gap(10.dp)
        Btn("Log out", { model.logout() }, Modifier.widthIn(min = 220.dp), kind = BtnKind.Quiet)
    }
}

// =====================================================================
// MAIN: four tabs, a bottom bar on phones and a side rail on wide screens
// =====================================================================
private class TabItem(val tab: Tab, val label: String, val icon: ImageVector)

private val TABS = listOf(
    TabItem(Tab.Feed, "Feed", Icons.Feed),
    TabItem(Tab.Buddies, "Buddies", Icons.Buddies),
    TabItem(Tab.Food, "Food", Icons.Food),
    TabItem(Tab.Profile, "Profile", Icons.Profile),
)

@Composable
private fun Main(model: AppModel) {
    val lists = remember { Tab.entries.associateWith { LazyListState() } }
    var lastTab by remember { mutableStateOf(model.tab) }
    LaunchedEffect(model.tab) {
        // tapping the tab you're on scrolls it back to the top
        if (lastTab == model.tab) lists.getValue(model.tab).animateScrollToItem(0)
        lastTab = model.tab
    }
    BackHandler(model.settingsOpen && model.tab == Tab.Profile) { model.settingsOpen = false }
    BackHandler(model.tab != Tab.Feed) { model.tab = Tab.Feed }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 840.dp
        if (wide) {
            Row(Modifier.fillMaxSize()) {
                Rail(model, Modifier.windowInsetsPadding(WindowInsets.safeDrawing))
                Box(Modifier.weight(1f).fillMaxHeight()) { TabContent(model, lists.getValue(model.tab), bottomBar = false) }
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f).fillMaxWidth()) { TabContent(model, lists.getValue(model.tab), bottomBar = true) }
                BottomBar(model)
            }
        }
        // behind the phone's status bar: scrolled content doesn't run into the clock and icons
        Box(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).background(C.bg))
    }
}

private fun select(model: AppModel, tab: Tab) {
    if (model.tab == tab && tab == Tab.Profile) model.settingsOpen = false
    model.tab = tab
    if (tab == Tab.Food) model.foodToday()
}

@Composable
private fun TabContent(model: AppModel, list: LazyListState, bottomBar: Boolean) {
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val padding = PaddingValues(top = top + 20.dp, bottom = if (bottomBar) 28.dp else 48.dp)
    when (model.tab) {
        Tab.Feed -> FeedScreen(model, list, padding)
        Tab.Buddies -> BuddiesScreen(model, list, padding)
        Tab.Food -> FoodScreen(model, list, padding)
        Tab.Profile -> ProfileScreen(model, list, padding)
    }
}

/** A screen's rows: centred, at most 640 dp wide. */
fun LazyListScope.row(key: Any? = null, content: @Composable ColumnScope.() -> Unit) {
    item(key) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(horizontal = 18.dp), content = content)
        }
    }
}

@Composable
fun Screen(list: LazyListState, padding: PaddingValues, content: LazyListScope.() -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), state = list, contentPadding = padding, content = content)
}

@Composable
private fun BottomBar(model: AppModel) {
    Column(Modifier.fillMaxWidth().background(C.surface)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(C.line))
        Row(
            Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars).height(66.dp).padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TABS.take(2).forEach { BarItem(model, it, Modifier.weight(1f)) }
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Box(
                    Modifier.size(52.dp).clip(CircleShape).background(C.brandRound)
                        .tap(label = "Add a workout") { model.sheet = Sheet.NewPost }
                        .semantics { contentDescription = "Add a workout" },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Plus, tint = C.onAccent, size = 24.dp) }
            }
            TABS.drop(2).forEach { BarItem(model, it, Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun BarItem(model: AppModel, item: TabItem, modifier: Modifier) {
    val on = model.tab == item.tab
    val badge = if (item.tab == Tab.Buddies) model.incoming.size else 0
    Column(
        modifier.fillMaxHeight().clip(RoundedCornerShape(14.dp)).tap(role = Role.Tab) { select(model, item.tab) }
            .semantics { selected = on; contentDescription = item.label + if (badge > 0) ", $badge buddy requests" else "" },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(Modifier.size(5.dp).clip(CircleShape).background(if (on) C.accent else Color.Transparent))
        Gap(4.dp)
        Box {
            Icon(item.icon, tint = if (on) C.ink else C.faint, size = 24.dp)
            if (badge > 0) CountBadge(badge, Modifier.align(Alignment.TopEnd).offset(x = 10.dp, y = (-6).dp))
        }
        Gap(3.dp)
        Txt(item.label, if (on) Ty.tiny.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold) else Ty.tiny, if (on) C.ink else C.muted, maxLines = 1)
    }
}

@Composable
private fun Rail(model: AppModel, modifier: Modifier) {
    Column(Modifier.width(248.dp).fillMaxHeight().background(C.surface).then(modifier).padding(horizontal = 16.dp, vertical = 24.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 8.dp)) {
            PlateLogo(32.dp)
            HGap(10.dp)
            Txt("Setmate", Ty.title.copy(fontSize = 20.sp))
        }
        Gap(32.dp)
        TABS.forEach { item ->
            val on = model.tab == item.tab
            val badge = if (item.tab == Tab.Buddies) model.incoming.size else 0
            Row(
                Modifier.fillMaxWidth().height(50.dp).clip(RoundedCornerShape(14.dp))
                    .background(if (on) C.ink.copy(alpha = 0.07f) else Color.Transparent)
                    .tap(role = Role.Tab) { select(model, item.tab) }
                    .semantics { selected = on }
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(item.icon, tint = if (on) C.ink else C.muted)
                HGap(14.dp)
                Txt(item.label, if (on) Ty.bodyStrong else Ty.body, if (on) C.ink else C.muted, Modifier.weight(1f))
                if (badge > 0) CountBadge(badge)
            }
            Gap(4.dp)
        }
        Gap(20.dp)
        Btn("Add a workout", { model.sheet = Sheet.NewPost }, Modifier.fillMaxWidth(), icon = Icons.Plus)
    }
}

// =====================================================================
// SHEETS AND TOASTS
// =====================================================================
@Composable
private fun SheetHost(model: AppModel) {
    val sheet = model.sheet
    var shown by remember { mutableStateOf<Sheet?>(null) }
    if (sheet != null) shown = sheet
    val visible = sheet != null
    val close = { model.sheet = null }
    BackHandler(visible) { close() }
    AnimatedVisibility(visible, enter = fadeIn(tween(160)), exit = fadeOut(tween(160))) {
        Box(
            Modifier.fillMaxSize().background(C.scrim)
                .clickable(remember { MutableInteractionSource() }, indication = null, onClickLabel = "Close", role = Role.Button) { close() },
        )
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 840.dp
        val maxH = maxHeight
        AnimatedVisibility(
            visible,
            modifier = Modifier.align(if (wide) Alignment.Center else Alignment.BottomCenter),
            enter = slideInVertically(tween(260)) { it / (if (wide) 6 else 1) } + fadeIn(tween(200)),
            exit = slideOutVertically(tween(200)) { it / (if (wide) 6 else 1) } + fadeOut(tween(160)),
        ) {
            val shape = if (wide) RoundedCornerShape(28.dp) else RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
            // keyboard: focus moves into the sheet when it opens, and Escape closes it
            val focus = remember { FocusRequester() }
            LaunchedEffect(shown) { if (shown != null) quietly { focus.requestFocus() } }
            Box(
                Modifier.widthIn(max = 580.dp).fillMaxWidth()
                    .onPreviewKeyEvent { e ->
                        if (e.keyOf == Key.Escape && e.type == KeyEventType.KeyDown) { close(); true } else false
                    }
                    .focusRequester(focus).focusable()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .heightIn(max = maxH * (if (wide) 0.88f else 0.94f))
                    .clip(shape).background(C.surface)
                    .clickable(remember { MutableInteractionSource() }, indication = null) {}
                    .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime)),
            ) {
                shown?.let { s -> key(s) { SheetContent(model, s, close) } }
            }
        }
    }
}

@Composable
private fun ToastHost(model: AppModel) {
    BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.union(WindowInsets.ime))) {
        val bottom = if (maxWidth >= 840.dp || model.sheet != null || model.phase != Phase.Ready) 24.dp else 92.dp
        Column(
            Modifier.align(Alignment.BottomCenter).padding(bottom = bottom, start = 16.dp, end = 16.dp).widthIn(max = 480.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            model.toasts.forEach { t ->
                key(t.id) {
                    Row(
                        Modifier.padding(top = 8.dp).clip(RoundedCornerShape(14.dp)).background(C.ink)
                            .padding(start = 16.dp, end = if (t.action != null) 4.dp else 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Txt(t.text, Ty.label, C.bg, Modifier.padding(vertical = 12.dp).weight(1f, fill = false))
                        if (t.action != null) {
                            Box(
                                Modifier.padding(start = 8.dp).heightIn(min = 48.dp).clip(RoundedCornerShape(10.dp))
                                    .clickable(role = Role.Button) { model.toasts.remove(t); t.onAction?.invoke() }
                                    .padding(horizontal = 12.dp),
                                contentAlignment = Alignment.Center,
                            ) { Txt(t.action, Ty.button, C.toastAction) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun QuoteBlock(model: AppModel, slot: String, pool: String = "gen", big: Boolean = false) {
    val text = model.quote(slot, pool)
    if (big) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(C.surface).padding(start = 20.dp, end = 12.dp, top = 18.dp, bottom = 8.dp)) {
            // the bar runs the height of the quote, one line or three (drawn, not measured:
            // intrinsic sizes can wrap a nearly full line that really fits on one)
            val palette = C
            Row(Modifier.drawBehind {
                val w = 4.dp.toPx()
                val inset = 4.dp.toPx()
                val h = (size.height - 2 * inset).coerceAtLeast(w)
                drawRoundRect(palette.brandVertical(inset, inset + h), Offset(0f, inset), Size(w, h), CornerRadius(w / 2))
            }) {
                HGap(18.dp)
                Txt(text, Ty.heading.copy(fontSize = 18.sp, lineHeight = 26.sp), C.ink, Modifier.weight(1f).padding(end = 8.dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Note(if (pool == "food") "Fuel up" else "Daily push", Modifier.weight(1f).padding(start = 16.dp))
                Btn("Another one", { model.anotherQuote(slot, pool) }, kind = BtnKind.Quiet, small = true)
            }
        }
    } else {
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp, horizontal = 2.dp), verticalAlignment = Alignment.Top) {
            Box(Modifier.padding(top = 3.dp).width(3.dp).height(18.dp).clip(CircleShape).background(C.brandVertical()))
            HGap(12.dp)
            Txt(text, Ty.small.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Medium), C.muted, Modifier.weight(1f))
        }
    }
}
