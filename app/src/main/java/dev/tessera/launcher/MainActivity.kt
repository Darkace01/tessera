package dev.tessera.launcher

import android.app.ActivityOptions
import android.app.role.RoleManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.graphics.drawable.toDrawable
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker
import dev.tessera.launcher.assist.Assistant
import dev.tessera.launcher.data.AppEntry
import dev.tessera.launcher.data.Card
import dev.tessera.launcher.data.LauncherState
import dev.tessera.launcher.data.Motion
import dev.tessera.launcher.data.during
import dev.tessera.launcher.data.packageOf
import dev.tessera.launcher.data.pairOf
import dev.tessera.launcher.data.recordLaunch
import dev.tessera.launcher.guard.GuardActivity
import dev.tessera.launcher.guard.Verdict
import dev.tessera.launcher.ui.Actions
import dev.tessera.launcher.ui.Hinge
import dev.tessera.launcher.ui.Home
import dev.tessera.launcher.ui.IconLook
import dev.tessera.launcher.ui.LocalActions
import dev.tessera.launcher.ui.LocalAppGlyphs
import dev.tessera.launcher.ui.LocalCardOpacity
import dev.tessera.launcher.ui.LocalIconLook
import dev.tessera.launcher.ui.LocalPairs
import dev.tessera.launcher.ui.LocalWallpaperVisible
import dev.tessera.launcher.ui.OPENING_LIMIT
import dev.tessera.launcher.ui.Opening
import dev.tessera.launcher.ui.OpeningApp
import dev.tessera.launcher.ui.cards.rememberMinute
import dev.tessera.launcher.ui.theme.TesseraTheme
import dev.tessera.launcher.ui.theme.isDark
import java.time.LocalTime
import java.util.UUID
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

class MainActivity : FragmentActivity(), Actions {
    private val homePresses = MutableSharedFlow<Unit>(0, 1, BufferOverflow.DROP_OLDEST)
    private val snackbar = SnackbarHostState()
    private var opening by mutableStateOf<Opening?>(null)
    private var hinge by mutableStateOf<Hinge?>(null)
    private var pendingWidget: Int? = null
    private var wallpaperWindow = false

    private val permission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) message("Permission not granted. You can allow it in App info.")
    }
    private val role = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {}
    private val bindWidget = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val id = pendingWidget ?: return@registerForActivityResult
        if (result.resultCode == RESULT_OK) configureWidget(id) else dropWidget(id)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        wallpaperWindow = getPreferences(MODE_PRIVATE).getBoolean(WALLPAPER, false)
        if (wallpaperWindow) setTheme(R.style.Theme_Tessera_Wallpaper)
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
        pendingWidget = savedInstanceState?.getInt(PENDING_WIDGET, -1)?.takeIf { it >= 0 }
        trackHinge()
        lifecycleScope.launch {
            val cards = graph.store.current().cards
            graph.widgets.deleteOrphans(cards, pendingWidget)
        }
        setContent {
            val state by graph.store.state.collectAsStateWithLifecycle()
            val saved = state ?: return@setContent
            val minute = rememberMinute()
            val current = remember(saved, minute) { saved.during(System.currentTimeMillis()) }
            TesseraTheme(current.settings.theme, current.settings.accent, current.settings.font, current.settings.textScale, current.settings.motion, current.settings.customAccent, current.settings.backdrop, current.settings.touchStrength, current.settings.corners) {
                val dark = isDark(current.settings.theme, current.settings.backdrop)
                val view = LocalView.current
                LaunchedEffect(dark) {
                    val bars = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    enableEdgeToEdge(bars, bars)
                }
                LaunchedEffect(current.settings.hideStatusBar) {
                    WindowCompat.getInsetsController(window, view).run {
                        systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                        if (current.settings.hideStatusBar) hide(WindowInsetsCompat.Type.statusBars()) else show(WindowInsetsCompat.Type.statusBars())
                    }
                }
                val wallpaper = current.settings.showWallpaper
                val background = MaterialTheme.colorScheme.background.toArgb()
                LaunchedEffect(wallpaper, background) { applyWallpaper(wallpaper, background) }
                val photos by graph.backdrops.version.collectAsStateWithLifecycle()
                val photo by produceState<Bitmap?>(null, photos, dark) { value = graph.backdrops.load(dark) }
                LaunchedEffect(wallpaper, current.settings.backdropBlur) { if (Build.VERSION.SDK_INT >= 31) window.setBackgroundBlurRadius(if (wallpaper) (current.settings.backdropBlur * resources.displayMetrics.density).toInt() else 0) }
                val look = remember(current.settings, current.marks) { IconLook(current.settings.iconBackground, current.settings.iconShape, current.marks) }
                val actions = remember { this@MainActivity as Actions }
                CompositionLocalProvider(LocalActions provides actions, LocalWallpaperVisible provides (wallpaper || photo != null), LocalCardOpacity provides current.settings.cardOpacity, LocalAppGlyphs provides current.glyphs, LocalIconLook provides look, LocalPairs provides current.pairs) {
                    photo?.let { Image(remember(it) { it.asImageBitmap() }, null, Modifier.fillMaxSize().blur(current.settings.backdropBlur.dp), contentScale = ContentScale.Crop) }
                    Home(current, saved, hinge, homePresses, snackbar)
                    OpeningApp({ opening }, current.settings)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.hasCategory(Intent.CATEGORY_HOME)) homePresses.tryEmit(Unit)
    }

    override fun onStart() {
        super.onStart()
        graph.widgets.startListening()
        graph.hub.ensureConnected()
    }

    override fun onResume() {
        super.onResume()
        graph.usage.refresh()
    }

    override fun onStop() {
        super.onStop()
        opening = null
        graph.widgets.stopListening()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_BACKGROUND) graph.icons.trim()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        pendingWidget?.let { outState.putInt(PENDING_WIDGET, it) }
    }

    private fun applyWallpaper(visible: Boolean, background: Int) {
        if (visible != wallpaperWindow) {
            getPreferences(MODE_PRIVATE).edit(commit = true) { putBoolean(WALLPAPER, visible) }
            startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        } else if (!visible) {
            window.setBackgroundDrawable(background.toDrawable())
        }
    }

    private fun trackHinge() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                WindowInfoTracker.getOrCreate(this@MainActivity).windowLayoutInfo(this@MainActivity).collect { info ->
                    val fold = info.displayFeatures.filterIsInstance<FoldingFeature>().firstOrNull { it.isSeparating }
                    val density = resources.displayMetrics.density
                    hinge = fold?.let {
                        val vertical = it.orientation == FoldingFeature.Orientation.VERTICAL
                        Hinge(
                            vertical,
                            (if (vertical) it.bounds.left else it.bounds.top) / density,
                            (if (vertical) it.bounds.right else it.bounds.bottom) / density,
                        )
                    }
                }
            }
        }
    }

    override fun launch(entry: AppEntry, bounds: Rect?) {
        if (opening != null) return
        lifecycleScope.launch {
            val pair = graph.store.current().pairOf(entry.key)
            for (name in pair?.members?.map(::packageOf) ?: listOf(entry.packageName)) {
                val verdict = graph.guard.check(name)
                if (verdict == Verdict.Allow) continue
                GuardActivity.show(this@MainActivity, name, verdict, entry.key)
                return@launch
            }
            if (pair != null) return@launch graph.openPair(this@MainActivity, pair)
            val grows = bounds != null && !entry.isWork && graph.store.current().settings.motion != Motion.Off
            val mine = if (grows && opening == null) Opening(entry, bounds) else null
            if (mine != null) {
                opening = mine
                withTimeoutOrNull(OPENING_LIMIT) { mine.covered.await() }
            }
            val source = bounds?.let { android.graphics.Rect(it.left.toInt(), it.top.toInt(), it.right.toInt(), it.bottom.toInt()) }
            val options = source?.takeIf { mine == null }?.let { ActivityOptions.makeScaleUpAnimation(window.decorView, it.left, it.top, it.width(), it.height()).toBundle() }
            if (graph.apps.launch(entry, source, options, this@MainActivity, quiet = mine != null)) {
                edit { it.recordLaunch(entry.key, LocalTime.now().hour) }
                if (mine != null) delay(OPENING_LIMIT)
            } else {
                message("Couldn't open ${entry.label}")
                graph.apps.refresh()
            }
            if (opening === mine) opening = null
        }
    }

    override fun open(intent: Intent): Boolean {
        val opened = runCatching { startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
        if (!opened && intent.action != Intent.ACTION_WEB_SEARCH) message("No app can open that")
        return opened
    }

    override fun edit(change: (LauncherState) -> LauncherState) = graph.store.update(change)

    override fun authenticate(title: String, onSuccess: () -> Unit) {
        if (!graph.guard.canAuthenticate()) {
            message("Set a screen lock on this device first.")
            return
        }
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onSuccess()
        }
        val info = BiometricPrompt.PromptInfo.Builder().setTitle(title).setAllowedAuthenticators(BIOMETRIC_WEAK or DEVICE_CREDENTIAL).build()
        BiometricPrompt(this, ContextCompat.getMainExecutor(this), callback).authenticate(info)
    }

    override fun requestPermission(permission: String) {
        val asked = getPreferences(MODE_PRIVATE)
        if (asked.getBoolean(permission, false) && !shouldShowRequestPermissionRationale(permission) &&
            checkSelfPermission(permission) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
            return
        }
        asked.edit { putBoolean(permission, true) }
        this.permission.launch(permission)
    }

    override fun becomeDefault() {
        if (Build.VERSION.SDK_INT >= 29) {
            val roles = getSystemService(RoleManager::class.java)
            if (roles.isRoleAvailable(RoleManager.ROLE_HOME) && !roles.isRoleHeld(RoleManager.ROLE_HOME)) {
                role.launch(roles.createRequestRoleIntent(RoleManager.ROLE_HOME))
                return
            }
        }
        open(Intent(Settings.ACTION_HOME_SETTINGS))
    }

    override fun isDefault(): Boolean {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        return packageManager.resolveActivity(home, android.content.pm.PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName == packageName
    }

    override fun message(text: String) {
        lifecycleScope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(text)
        }
    }

    override fun ask(assistant: Assistant, question: String) {
        guarded(assistant.packageName) {
            if (assistant.takesText && open(graph.assistants.textIntent(assistant.packageName, question))) return@guarded
            getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Question", question))
            val opened = graph.assistants.openIntent(assistant.packageName)?.let(::open) ?: showAssist(null)
            message(if (opened) "Question copied. Paste it in ${assistant.label}." else "Couldn't open ${assistant.label}. Your question is copied.")
        }
    }

    private fun guarded(name: String, action: () -> Unit) {
        lifecycleScope.launch {
            val verdict = graph.guard.check(name)
            if (verdict == Verdict.Allow) action() else GuardActivity.show(this@MainActivity, name, verdict, graph.apps.findByPackage(name)?.key)
        }
    }

    override fun addWidget(info: AppWidgetProviderInfo) {
        val id = graph.widgets.allocate()
        pendingWidget = id
        if (graph.widgets.bind(id, info)) {
            configureWidget(id)
        } else {
            runCatching { bindWidget.launch(graph.widgets.bindIntent(id, info)) }.onFailure { dropWidget(id) }
        }
    }

    private fun configureWidget(id: Int) {
        if (!graph.widgets.needsConfiguration(id)) return finishWidget(id)
        if (!graph.widgets.configure(this, id, CONFIGURE_WIDGET)) dropWidget(id)
    }

    private fun finishWidget(id: Int) {
        pendingWidget = null
        val card = Card.Widget(UUID.randomUUID().toString(), id, graph.widgets.defaultHeight(id))
        edit { it.copy(cards = it.cards + card) }
        message("Widget added at the end of your cards")
    }

    private fun dropWidget(id: Int) {
        pendingWidget = null
        graph.widgets.delete(id)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != CONFIGURE_WIDGET) return
        val id = pendingWidget ?: return
        if (resultCode == RESULT_OK) finishWidget(id) else dropWidget(id)
    }

    private companion object {
        const val WALLPAPER = "wallpaper"
        const val PENDING_WIDGET = "pendingWidget"
        const val CONFIGURE_WIDGET = 4107
    }
}
