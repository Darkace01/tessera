package dev.tessera.launcher.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tessera.launcher.data.Card
import dev.tessera.launcher.data.LauncherState
import dev.tessera.launcher.data.Motion
import dev.tessera.launcher.data.SwipeDownAction
import dev.tessera.launcher.data.SwipeUpAction
import dev.tessera.launcher.data.TourStep
import dev.tessera.launcher.data.addDrawer
import dev.tessera.launcher.data.collapseAll
import dev.tessera.launcher.data.tourSteps
import dev.tessera.launcher.games.GameKind
import dev.tessera.launcher.graph
import dev.tessera.launcher.guard.GuardService
import dev.tessera.launcher.guard.openShade
import dev.tessera.launcher.ui.cards.CardsPane
import dev.tessera.launcher.ui.cards.NoteScreen
import dev.tessera.launcher.ui.cards.rememberMinute
import dev.tessera.launcher.ui.conversations.ConversationsPane
import dev.tessera.launcher.ui.feeds.FeedScreen
import dev.tessera.launcher.ui.games.GamesScreen
import dev.tessera.launcher.ui.motion.LocalPaneActive
import dev.tessera.launcher.ui.motion.appear
import dev.tessera.launcher.ui.motion.lively
import dev.tessera.launcher.ui.motion.popIn
import dev.tessera.launcher.ui.motion.popOut
import dev.tessera.launcher.ui.search.SearchOverlay
import dev.tessera.launcher.ui.settings.DigestScreen
import dev.tessera.launcher.ui.settings.FocusScreen
import dev.tessera.launcher.ui.settings.HiddenAppsScreen
import dev.tessera.launcher.ui.settings.SettingsScreen
import dev.tessera.launcher.ui.settings.SetupScreen
import dev.tessera.launcher.ui.settings.UsageScreen
import dev.tessera.launcher.ui.settings.missingAccess
import dev.tessera.launcher.ui.tiles.AllApps
import dev.tessera.launcher.ui.tiles.AppSheet
import dev.tessera.launcher.ui.tiles.DockEditor
import dev.tessera.launcher.ui.tiles.DrawerFiller
import dev.tessera.launcher.ui.tiles.DrawerSheet
import dev.tessera.launcher.ui.tiles.TilesPane
import dev.tessera.launcher.ui.tiles.tilesModel
import dev.tessera.launcher.ui.touch.Button
import dev.tessera.launcher.ui.touch.LocalTouch
import dev.tessera.launcher.ui.touch.TextButton
import dev.tessera.launcher.ui.touch.Touch
import dev.tessera.launcher.ui.touch.clickable
import kotlin.math.abs
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

@Composable
fun Home(state: LauncherState, saved: LauncherState, hinge: Hinge?, homePresses: Flow<Unit>, snackbar: SnackbarHostState) {
    val context = LocalContext.current
    val graph = context.graph
    val actions = LocalActions.current
    val scope = rememberCoroutineScope()
    val installed by graph.apps.installed.collectAsStateWithLifecycle()
    val badges by graph.hub.badges.collectAsStateWithLifecycle()
    val usage by graph.usage.today.collectAsStateWithLifecycle()
    val now = rememberMinute()
    val focused = state.focus.isActive(now)
    val model = remember(state.homeDrawers, state.favourites, state.appPrefs, state.focus, state.pairs, installed, focused) { tilesModel(state, installed, focused) }

    var overlay by rememberSaveable { mutableStateOf(Overlay.None) }
    var menuFor by rememberSaveable { mutableStateOf<String?>(null) }
    var menuSuggested by rememberSaveable { mutableStateOf(false) }
    var drawerMenu by rememberSaveable { mutableStateOf<String?>(null) }
    var filling by rememberSaveable { mutableStateOf<String?>(null) }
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
    LaunchedEffect(pager) {
        snapshotFlow { !pager.isScrollInProgress && pager.currentPageOffsetFraction != 0f }.collectLatest { stranded ->
            if (stranded) {
                delay(400)
                pager.scrollToPage(pager.currentPage)
            }
        }
    }

    val touch by rememberUpdatedState(LocalTouch.current)
    val focus = LocalFocusManager.current
    LaunchedEffect(pager) {
        snapshotFlow { pager.currentPage }.drop(1).collect {
            focus.clearFocus(true)
            touch?.play(Touch.Tap)
        }
    }

    val display = LocalWindowInfo.current.containerDpSize
    val paged = paneLayout(display.width.value, display.height.value, hinge) == PaneLayout.Pager
    val steps = remember(state.settings, paged) { tourSteps(state.settings, paged) }
    var tourAt by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(state.touring) { if (!state.touring) tourAt = 0 }
    val reached: (TourStep) -> Unit = { step ->
        if (state.touring && steps.getOrNull(tourAt) == step) {
            tourAt++
            touch?.play(Touch.Confirm)
        }
    }
    val arrived by rememberUpdatedState(reached)
    LaunchedEffect(pager) {
        snapshotFlow { pager.settledPage }.drop(1).collect {
            if (it == Space.Cards.ordinal) arrived(TourStep.Cards) else if (it == Space.Conversations.ordinal) arrived(TourStep.Chats)
        }
    }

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
            if (overlay == Overlay.Setup) actions.edit { it.copy(setupSeen = true) }
            overlay = if (overlay == Overlay.Hidden || overlay == Overlay.Digest) Overlay.Settings else Overlay.None
            return@BackHandler
        }
        if (pager.currentPage != Space.Tiles.ordinal) scope.launch { pager.animateScrollToPage(Space.Tiles.ordinal) }
    }

    var resumed by remember { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        resumed = true
        onPauseOrDispose { resumed = false }
    }
    LaunchedEffect(resumed, state.onboarded, state.setupSeen) {
        if (!resumed || !state.onboarded || state.setupSeen || !actions.isDefault()) return@LaunchedEffect
        if (missingAccess(graph).isEmpty()) actions.edit { it.copy(setupSeen = true) } else overlay = Overlay.Setup
    }
    val host = LocalActivity.current
    val closing by rememberUpdatedState(state.settings.closeOnLeave)
    var away by remember { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        if (host?.isChangingConfigurations == true) return@LifecycleEventEffect
        focus.clearFocus(true)
        away = true
        if (overlay == Overlay.Search || overlay == Overlay.All) overlay = Overlay.None
        if (closing) actions.edit { it.collapseAll(true) }
    }
    LaunchedEffect(resumed) {
        if (!resumed) return@LaunchedEffect
        delay(300)
        away = false
    }
    val still = state.settings.motion == Motion.Off
    val depth by animateFloatAsState(if (overlay == Overlay.None || still) 1f else 0.94f, lively(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow), label = "depth")
    val slide = lively<IntOffset>(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow, IntOffset.VisibilityThreshold)
    val rising: (Int) -> EnterTransition = { part -> if (still) EnterTransition.None else fadeIn() + slideInVertically(slide) { it / part } }
    val sinking: (Int) -> ExitTransition = { part -> if (still || away) ExitTransition.None else fadeOut() + slideOutVertically(slide) { it / part } }

    val background = MaterialTheme.colorScheme.background
    val scrim = if (LocalWallpaperVisible.current) Modifier.background(background.copy(alpha = state.settings.wallpaperDim)) else Modifier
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
                onMenuOpened = { reached(TourStep.Menu) },
                onDrawerToggle = { reached(TourStep.Drawer) },
                onFocus = { overlay = Overlay.Focus },
                onPullDown = { left ->
                    reached(if (left) TourStep.PullLeft else TourStep.PullRight)
                    when (state.settings.pullDown(left)) {
                        SwipeDownAction.Search -> overlay = Overlay.Search
                        SwipeDownAction.Notifications -> if (!openShade(context)) actions.message("Turn on the guard service in Settings to use this gesture.")
                        SwipeDownAction.Nothing -> Unit
                    }
                },
                onDoubleTap = {
                    if (state.settings.doubleTapToLock) touch?.play(Touch.Confirm)
                    if (state.settings.doubleTapToLock && !GuardService.lockScreen() && graph.guard.serviceEnabled().not()) {
                        actions.message("Turn on the guard service in Settings to turn off the screen this way.")
                    }
                },
                onAppMenu = {
                    reached(TourStep.App)
                    menuSuggested = false
                    menuFor = it.key
                },
                onSuggestedMenu = {
                    menuSuggested = true
                    menuFor = it.key
                },
                onGames = { overlay = Overlay.Games },
                onDrawerMenu = { drawerMenu = it.id },
                onNewDrawer = { naming = true },
                onFillDrawer = {
                    filling = it.id
                    overlay = Overlay.Drawer
                },
                onAllApps = { overlay = Overlay.All },
                onNews = { overlay = Overlay.News },
                onSwipeUp = {
                    reached(TourStep.Up)
                    when (state.settings.swipeUp) {
                        SwipeUpAction.Apps -> overlay = Overlay.All
                        SwipeUpAction.Search -> overlay = Overlay.Search
                        SwipeUpAction.Notifications -> if (!openShade(context)) actions.message("Turn on the guard service in Settings to use this gesture.")
                        SwipeUpAction.Nothing -> Unit
                    }
                },
                onAddToDock = { overlay = Overlay.Dock },
                dockEditing = dockEditing,
                onDockEditing = { dockEditing = it },
                onGlance = if (layout == PaneLayout.Pager && state.settings.showGlance) ({ scope.launch { pager.animateScrollToPage(Space.Cards.ordinal) } }) else null,
                modifier = modifier,
            )
        }
        val sidePane: @Composable (Space, PaddingValues) -> Unit = { space, padding ->
            val clear = if (typing) PaddingValues(top = padding.calculateTopPadding()) else padding
            if (space == Space.Cards) CardsPane(state, saved, clear, openNote, open) else ConversationsPane(state, focused, clear)
        }

        CompositionLocalProvider(LocalPaneActive provides (resumed && overlay == Overlay.None)) { Box(Modifier.fillMaxSize().graphicsLayer {
            scaleX = depth
            scaleY = depth
        }.windowInsetsPadding(insets.only(WindowInsetsSides.Horizontal))) {
            when (layout) {
                PaneLayout.Pager -> HorizontalPager(pager, Modifier.fillMaxSize(), beyondViewportPageCount = 1, key = { it }) { page ->
                    val space = Space.entries[page]
                    val padding = PaddingValues(top = top, bottom = bottom + EDGE)
                    val front by remember { derivedStateOf { pager.currentPage == page } }
                    CompositionLocalProvider(LocalPaneActive provides (LocalPaneActive.current && front)) {
                        Box(
                            Modifier.fillMaxSize().graphicsLayer {
                                val away = if (still) 0f else abs(pager.currentPage - page + pager.currentPageOffsetFraction).coerceIn(0f, 1f)
                                alpha = 1 - away * 0.6f
                                scaleX = 1 - away * 0.1f
                                scaleY = scaleX
                            }.padding(horizontal = 10.dp).then(if (space == Space.Tiles) Modifier else Modifier.imePadding()),
                        ) {
                            if (space == Space.Tiles) tiles(Modifier, padding) else sidePane(space, padding)
                        }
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
        } }

        if (state.settings.hideStatusBar && LocalWindowInfo.current.isWindowFocused) StatusStrip(strip)

        AnimatedVisibility(overlay == Overlay.Search, enter = rising(12), exit = sinking(12)) {
            SearchOverlay(state, model.entries, focused, badges, { menuFor = it.key }, { overlay = Overlay.Games }) { overlay = Overlay.None }
        }
        AnimatedVisibility(overlay == Overlay.All, enter = rising(2), exit = sinking(2)) {
            AllApps(state, model, badges, { menuFor = it.key }, { overlay = Overlay.Search }) { overlay = Overlay.None }
        }
        val paged = overlay != Overlay.None && overlay != Overlay.Search && overlay != Overlay.All
        AnimatedVisibility(paged, enter = if (still) EnterTransition.None else fadeIn() + scaleIn(lively(Spring.DampingRatioNoBouncy, Spring.StiffnessMedium), 0.92f), exit = if (still) ExitTransition.None else fadeOut() + scaleOut(targetScale = 0.92f)) {
            val shown = remember { mutableStateOf(overlay) }
            if (paged) shown.value = overlay
            AnimatedContent(
                shown.value,
                transitionSpec = {
                    val way = if (targetState == Overlay.Hidden || targetState == Overlay.Digest) 1 else -1
                    if (still) EnterTransition.None togetherWith ExitTransition.None
                    else (slideInHorizontally(slide) { way * it / 3 } + fadeIn()) togetherWith (slideOutHorizontally(slide) { -way * it / 3 } + fadeOut())
                },
                label = "screens",
            ) { screen -> when (screen) {
                Overlay.Settings -> SettingsScreen(saved, state.settings != saved.settings, { overlay = Overlay.Hidden }, { overlay = Overlay.Digest }, { overlay = Overlay.Setup }) { overlay = Overlay.None }
                Overlay.Focus -> FocusScreen(saved, installed) { overlay = Overlay.None }
                Overlay.Dock -> DockEditor(state, model) { overlay = Overlay.None }
                Overlay.Drawer -> {
                    val target = remember { filling }
                    target?.let { DrawerFiller(it, state, model) { overlay = Overlay.None } }
                }
                Overlay.Usage -> UsageScreen(state) { overlay = Overlay.None }
                Overlay.Note -> {
                    val shownNote = remember { openNote }
                    state.cards.firstOrNull { it.id == shownNote }?.let { card -> if (card is Card.Note) NoteScreen(card) { overlay = Overlay.None } }
                }
                Overlay.Setup -> SetupScreen {
                    actions.edit { it.copy(setupSeen = true) }
                    overlay = Overlay.None
                }
                Overlay.Games -> {
                    val chosen = remember { GameKind.entries.firstOrNull { it.name == openNote } }
                    GamesScreen(state, chosen) { overlay = Overlay.None }
                }
                Overlay.News -> FeedScreen(state) { overlay = Overlay.None }
                Overlay.Digest -> DigestScreen(state, installed) { overlay = Overlay.Settings }
                Overlay.Hidden -> HiddenAppsScreen(state, installed) { overlay = Overlay.Settings }
                else -> Unit
            } }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = bottom + 96.dp).widthIn(max = 480.dp).imePadding())
        val guiding = state.touring && state.onboarded && !focused && overlay == Overlay.None && menuFor == null && drawerMenu == null && !naming && !dockEditing
        AnimatedVisibility(guiding, Modifier.align(Alignment.TopCenter).padding(top = top + 72.dp).padding(horizontal = 16.dp), enter = popIn(), exit = popOut()) {
            TourCard(steps, tourAt.coerceAtMost(steps.size), state.settings, { tourAt++ }, {
                actions.edit { it.copy(touring = false) }
                scope.launch { pager.animateScrollToPage(Space.Tiles.ordinal) }
            })
        }
        if (!state.onboarded) Welcome()
    }

    menuFor?.let { key -> model.entries[key]?.let { AppSheet(it, state, menuSuggested, {
        overlay = Overlay.None
        dockEditing = true
    }) {
        menuFor = null
        menuSuggested = false
    } } }
    drawerMenu?.let { id -> DrawerSheet(id, state) { drawerMenu = null } }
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
    val pager = rememberPagerState { spaces.size }
    val focus = LocalFocusManager.current
    LaunchedEffect(pager) { snapshotFlow { pager.currentPage }.drop(1).collect { focus.clearFocus(true) } }
    HorizontalPager(pager, modifier.fillMaxSize(), pageSpacing = 14.dp, key = { it }) { page ->
        CompositionLocalProvider(LocalPaneActive provides (LocalPaneActive.current && pager.currentPage == page)) { pane(spaces[page], padding) }
    }
}

@Composable
private fun Welcome() {
    val actions = LocalActions.current
    val done = { actions.edit { it.copy(onboarded = true, touring = true) } }
    val ink = MaterialTheme.colorScheme.onBackground
    Box(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).clickable(enabled = false) {}.windowInsetsPadding(WindowInsets.safeDrawing),
        Alignment.Center,
    ) {
        Column(Modifier.widthIn(max = 420.dp).padding(28.dp), Arrangement.spacedBy(16.dp)) {
            Box(Modifier.size(96.dp)) {
                listOf(listOf(0, 0, 58, 26), listOf(0, 34, 26, 62), listOf(66, 0, 30, 31), listOf(34, 39, 62, 57)).forEachIndexed { index, (x, y, width, height) ->
                    Box(Modifier.offset(x.dp, y.dp).appear(index * 130).size(width.dp, height.dp).background(if (index == 2) MaterialTheme.colorScheme.primary else ink))
                }
            }
            Text("A calmer home screen", Modifier.appear(550), style = MaterialTheme.typography.headlineLarge, color = ink)
            Text(
                "Your apps are already sorted into drawers, with your cards and chats a swipe away.",
                Modifier.appear(650),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                "Next, a short tour lets you try each gesture. No ads, no account, no tracking.",
                Modifier.appear(750),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button({
                done()
                if (!actions.isDefault()) actions.becomeDefault()
            }, Modifier.appear(850).fillMaxWidth()) { Text("Make it my home app") }
            TextButton(done, Modifier.appear(900).fillMaxWidth()) { Text("Look around first") }
        }
    }
}
