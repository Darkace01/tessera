package dev.tessera.launcher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tessera.launcher.data.Card
import dev.tessera.launcher.data.LauncherState
import dev.tessera.launcher.data.SwipeDownAction
import dev.tessera.launcher.data.addDrawer
import dev.tessera.launcher.data.orderCards
import dev.tessera.launcher.data.orderDrawers
import dev.tessera.launcher.graph
import dev.tessera.launcher.guard.GuardService
import dev.tessera.launcher.ui.cards.CardsPane
import dev.tessera.launcher.ui.cards.NoteScreen
import dev.tessera.launcher.ui.cards.rememberMinute
import dev.tessera.launcher.ui.cards.title
import dev.tessera.launcher.ui.conversations.ConversationsPane
import dev.tessera.launcher.ui.search.SearchOverlay
import dev.tessera.launcher.ui.settings.FocusScreen
import dev.tessera.launcher.ui.settings.HiddenAppsScreen
import dev.tessera.launcher.ui.settings.ReorderScreen
import dev.tessera.launcher.ui.settings.SettingsScreen
import dev.tessera.launcher.ui.settings.UsageScreen
import dev.tessera.launcher.ui.tiles.AllApps
import dev.tessera.launcher.ui.tiles.AppSheet
import dev.tessera.launcher.ui.tiles.DockEditor
import dev.tessera.launcher.ui.tiles.DrawerSheet
import dev.tessera.launcher.ui.tiles.TilesPane
import dev.tessera.launcher.ui.tiles.tilesModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

@Composable
fun Home(state: LauncherState, hinge: Hinge?, homePresses: Flow<Unit>, snackbar: SnackbarHostState) {
    val graph = LocalContext.current.graph
    val actions = LocalActions.current
    val scope = rememberCoroutineScope()
    val installed by graph.apps.installed.collectAsStateWithLifecycle()
    val badges by graph.hub.badges.collectAsStateWithLifecycle()
    val usage by graph.usage.today.collectAsStateWithLifecycle()
    val now = rememberMinute()
    val focused = state.focus.isActive(now)
    val model = remember(state.drawers, state.favourites, state.appPrefs, state.focus, installed, focused) { tilesModel(state, installed, focused) }

    var overlay by rememberSaveable { mutableStateOf(Overlay.None) }
    var menuFor by rememberSaveable { mutableStateOf<String?>(null) }
    var drawerMenu by rememberSaveable { mutableStateOf<String?>(null) }
    var naming by rememberSaveable { mutableStateOf(false) }
    var dockEditing by rememberSaveable { mutableStateOf(false) }
    var openNote by rememberSaveable { mutableStateOf<String?>(null) }
    val open: (Overlay, String?) -> Unit = { next, note ->
        openNote = note
        overlay = next
    }
    LaunchedEffect(overlay) { if (overlay != Overlay.Note) openNote = null }
    val pager = rememberPagerState(Space.Tiles.ordinal) { Space.entries.size }
    val grid = rememberLazyGridState()

    LaunchedEffect(now / 60_000) { graph.usage.refresh() }
    LaunchedEffect(homePresses) {
        homePresses.collect {
            val covered = overlay != Overlay.None || menuFor != null || drawerMenu != null || naming || dockEditing
            overlay = Overlay.None
            menuFor = null
            drawerMenu = null
            naming = false
            dockEditing = false
            if (!covered) {
                if (pager.currentPage != Space.Tiles.ordinal) scope.launch { pager.animateScrollToPage(Space.Tiles.ordinal) } else scope.launch { grid.animateScrollToItem(0) }
            }
        }
    }
    BackHandler {
        if (dockEditing && overlay == Overlay.None) {
            dockEditing = false
            return@BackHandler
        }
        if (overlay != Overlay.None) {
            overlay = if (overlay == Overlay.Hidden) Overlay.Settings else Overlay.None
            return@BackHandler
        }
        if (pager.currentPage != Space.Tiles.ordinal) scope.launch { pager.animateScrollToPage(Space.Tiles.ordinal) }
    }

    val background = MaterialTheme.colorScheme.background
    val scrim = if (state.settings.showWallpaper) Modifier.background(background.copy(alpha = state.settings.wallpaperDim)) else Modifier
    BoxWithConstraints(Modifier.fillMaxSize().then(scrim)) {
        val layout = paneLayout(maxWidth.value, maxHeight.value, hinge)
        val insets = WindowInsets.systemBars.union(WindowInsets.displayCutout)
        val typing = WindowInsets.isImeVisible
        val vertical = insets.only(WindowInsetsSides.Vertical).asPaddingValues()
        val strip = if (state.settings.hideStatusBar) maxOf(vertical.calculateTopPadding(), 28.dp) else vertical.calculateTopPadding()
        val top = strip + 8.dp
        val bottom = vertical.calculateBottomPadding()

        val tiles: @Composable (Modifier, PaddingValues) -> Unit = { modifier, padding ->
            TilesPane(
                state = state,
                model = model,
                badges = badges,
                usage = usage,
                focused = focused,
                contentPadding = padding,
                grid = grid,
                onSearch = { overlay = Overlay.Search },
                onSettings = { overlay = Overlay.Settings },
                onFocus = { overlay = Overlay.Focus },
                onPullDown = {
                    when (state.settings.swipeDown) {
                        SwipeDownAction.Search -> overlay = Overlay.Search
                        SwipeDownAction.Notifications -> if (!GuardService.openShade()) actions.message("Turn on the guard service in Settings to use this gesture.")
                        SwipeDownAction.Nothing -> Unit
                    }
                },
                onDoubleTap = {
                    if (state.settings.doubleTapToLock && !GuardService.lockScreen() && graph.guard.serviceEnabled().not()) {
                        actions.message("Turn on the guard service in Settings to turn off the screen this way.")
                    }
                },
                onAppMenu = { menuFor = it.key },
                onDrawerMenu = { drawerMenu = it.id },
                onNewDrawer = { naming = true },
                onAllApps = { overlay = Overlay.All },
                onAddToDock = { overlay = Overlay.Dock },
                dockEditing = dockEditing,
                onDockEditing = { dockEditing = it },
                onGlance = if (layout == PaneLayout.Pager && state.settings.showGlance) ({ scope.launch { pager.animateScrollToPage(Space.Cards.ordinal) } }) else null,
                modifier = modifier,
            )
        }
        val sidePane: @Composable (Space, PaddingValues) -> Unit = { space, padding ->
            val clear = if (typing) PaddingValues(top = padding.calculateTopPadding()) else padding
            if (space == Space.Cards) CardsPane(state, clear, openNote, open) else ConversationsPane(state, focused, clear)
        }

        Box(Modifier.fillMaxSize().windowInsetsPadding(insets.only(WindowInsetsSides.Horizontal))) {
            when (layout) {
                PaneLayout.Pager -> HorizontalPager(pager, Modifier.fillMaxSize(), beyondViewportPageCount = 1, key = { it }) { page ->
                    val space = Space.entries[page]
                    val padding = PaddingValues(top = top, bottom = bottom + EDGE)
                    Box(Modifier.fillMaxSize().padding(horizontal = 10.dp).then(if (space == Space.Tiles) Modifier else Modifier.imePadding())) {
                        if (space == Space.Tiles) tiles(Modifier, padding) else sidePane(space, padding)
                    }
                }
                is PaneLayout.SideBySide -> Row(Modifier.fillMaxSize()) {
                    SidePager(Modifier.width(layout.first.dp).padding(start = 14.dp, end = 10.dp).imePadding(), PaddingValues(top = top, bottom = bottom + EDGE), sidePane)
                    Spacer(Modifier.width(layout.gap.dp))
                    tiles(Modifier.weight(1f).padding(horizontal = 10.dp), PaddingValues(top = top, bottom = bottom + EDGE))
                }
                is PaneLayout.Stacked -> Column(Modifier.fillMaxSize()) {
                    SidePager(Modifier.height(layout.first.dp).padding(horizontal = 14.dp), PaddingValues(top = top, bottom = EDGE), sidePane)
                    Spacer(Modifier.height(layout.gap.dp))
                    tiles(Modifier.weight(1f).padding(horizontal = 10.dp), PaddingValues(bottom = bottom + EDGE))
                }
                is PaneLayout.Triple -> Row(Modifier.fillMaxSize()) {
                    val padding = PaddingValues(top = top, bottom = bottom + EDGE)
                    Box(Modifier.width(layout.side.dp).padding(start = 16.dp, end = 8.dp).imePadding()) { sidePane(Space.Cards, padding) }
                    tiles(Modifier.weight(1f).padding(horizontal = 10.dp), padding)
                    Box(Modifier.width(layout.side.dp).padding(start = 8.dp, end = 16.dp).imePadding()) { sidePane(Space.Conversations, padding) }
                }
            }
        }

        if (state.settings.hideStatusBar && LocalWindowInfo.current.isWindowFocused) StatusStrip(strip)

        AnimatedVisibility(overlay == Overlay.Search, enter = fadeIn() + slideInVertically { it / 12 }, exit = fadeOut() + slideOutVertically { it / 12 }) {
            SearchOverlay(state, model.entries, focused, badges, { menuFor = it.key }) { overlay = Overlay.None }
        }
        AnimatedVisibility(overlay == Overlay.All, enter = fadeIn() + slideInVertically { it / 4 }, exit = fadeOut() + slideOutVertically { it / 4 }) {
            AllApps(state, model, badges, { menuFor = it.key }) { overlay = Overlay.None }
        }
        val paged = overlay != Overlay.None && overlay != Overlay.Search && overlay != Overlay.All
        AnimatedVisibility(paged, enter = fadeIn(), exit = fadeOut()) {
            val shown = remember { mutableStateOf(overlay) }
            if (paged) shown.value = overlay
            when (shown.value) {
                Overlay.Settings -> SettingsScreen(state, { overlay = Overlay.Hidden }) { overlay = Overlay.None }
                Overlay.Focus -> FocusScreen(state, installed) { overlay = Overlay.None }
                Overlay.Dock -> DockEditor(state, model) { overlay = Overlay.None }
                Overlay.Usage -> UsageScreen(state) { overlay = Overlay.None }
                Overlay.Note -> {
                    val shownNote = remember { openNote }
                    state.cards.firstOrNull { it.id == shownNote }?.let { card -> if (card is Card.Note) NoteScreen(card) { overlay = Overlay.None } }
                }
                Overlay.Drawers -> ReorderScreen("Drawer order", remember(state.drawers) { state.drawers.map { it.id to it.name } }, { ids -> actions.edit { it.orderDrawers(ids) } }) { overlay = Overlay.None }
                Overlay.Cards -> ReorderScreen("Card order", remember(state.cards) { state.cards.map { it.id to it.title } }, { ids -> actions.edit { it.orderCards(ids) } }) { overlay = Overlay.None }
                Overlay.Hidden -> HiddenAppsScreen(state, installed) { overlay = Overlay.Settings }
                else -> Unit
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = bottom + 96.dp).widthIn(max = 480.dp).imePadding())
        if (!state.onboarded) Welcome()
    }

    menuFor?.let { key -> model.entries[key]?.let { AppSheet(it, state, {
        overlay = Overlay.None
        dockEditing = true
    }) { menuFor = null } } }
    drawerMenu?.let { id -> DrawerSheet(id, state, { overlay = Overlay.Drawers }) { drawerMenu = null } }
    if (naming) {
        TextPrompt("New drawer", "", "Create", onDismiss = { naming = false }) { name ->
            actions.edit { it.addDrawer(name) }
            scope.launch { grid.animateScrollToItem(0) }
        }
    }
}

private val EDGE = 10.dp

@Composable
private fun SidePager(modifier: Modifier, padding: PaddingValues, pane: @Composable (Space, PaddingValues) -> Unit) {
    val spaces = listOf(Space.Cards, Space.Conversations)
    HorizontalPager(rememberPagerState { spaces.size }, modifier.fillMaxSize(), pageSpacing = 14.dp, key = { it }) { page -> pane(spaces[page], padding) }
}

@Composable
private fun Welcome() {
    val actions = LocalActions.current
    val done = { actions.edit { it.copy(onboarded = true) } }
    Box(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).clickable(enabled = false) {}.windowInsetsPadding(WindowInsets.safeDrawing),
        Alignment.Center,
    ) {
        Column(Modifier.widthIn(max = 420.dp).padding(28.dp), Arrangement.spacedBy(16.dp)) {
            Text("A calmer home screen", style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.onBackground)
            Text(
                "Your apps are already sorted into drawers. Swipe left or right for cards and conversations. Swipe up on the dock for every app from A to Z.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                "Touch and hold any app to move, lock, limit or hide it. No ads, no account, no tracking.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button({
                done()
                actions.becomeDefault()
            }, Modifier.fillMaxWidth()) { Text("Make it my home app") }
            TextButton(done, Modifier.fillMaxWidth()) { Text("Look around first") }
        }
    }
}
