package dev.tessera.launcher.guard

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import dev.tessera.launcher.data.AppEntry
import dev.tessera.launcher.data.AppFont
import dev.tessera.launcher.data.IconStyle
import dev.tessera.launcher.data.ThemeMode
import dev.tessera.launcher.data.packageOf
import dev.tessera.launcher.data.pairOf
import dev.tessera.launcher.graph
import dev.tessera.launcher.ui.AppIcon
import dev.tessera.launcher.ui.theme.TesseraTheme
import dev.tessera.launcher.ui.touch.Button
import dev.tessera.launcher.ui.touch.TextButton
import dev.tessera.launcher.usage.formatDuration
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class GuardActivity : FragmentActivity() {
    private var packageToGuard by mutableStateOf("")
    private var verdict by mutableStateOf(Verdict.NeedsUnlock)
    private var launchKey: String? = null
    private var prompting = false
    private var autoPrompted = false
    private var openingPair = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        read(intent)
        setContent {
            TesseraTheme(ThemeMode.Black, accent = 0, font = graph.store.state.value?.settings?.font ?: AppFont.ChakraPetch, touch = graph.store.state.value?.settings?.touchStrength ?: 0f) {
                BackHandler(onBack = ::leave)
                GuardScreen(
                    entry = graph.apps.findByPackage(packageToGuard),
                    verdict = verdict,
                    used = graph.usage.today.value[packageToGuard] ?: 0,
                    wait = graph.store.state.value?.pauses?.get(packageToGuard) ?: 0,
                    secure = graph.guard.canAuthenticate(),
                    onOpen = {
                        graph.guard.passPause(packageToGuard)
                        advance()
                    },
                    onUnlock = ::authenticate,
                    onExtend = {
                        lifecycleScope.launch {
                            graph.guard.allowMore(packageToGuard, 5)
                            advance()
                        }
                    },
                    onEndFocus = {
                        lifecycleScope.launch {
                            graph.store.updateNow { it.copy(focus = it.focus.stop(System.currentTimeMillis())) }
                            advance()
                        }
                    },
                    onLeave = ::leave,
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        read(intent)
    }

    override fun onResume() {
        super.onResume()
        graph.usage.refresh()
        if (verdict == Verdict.NeedsUnlock && !autoPrompted) {
            autoPrompted = true
            authenticate()
        }
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations && !prompting && !openingPair) finishAndRemoveTask()
    }

    private fun read(intent: Intent) {
        packageToGuard = intent.getStringExtra(EXTRA_PACKAGE).orEmpty()
        verdict = Verdict.entries.getOrElse(intent.getIntExtra(EXTRA_VERDICT, 0)) { Verdict.NeedsUnlock }
        launchKey = intent.getStringExtra(EXTRA_KEY)
        autoPrompted = false
    }

    private fun authenticate() {
        if (prompting || !graph.guard.canAuthenticate()) return
        prompting = true
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                prompting = false
                graph.guard.unlock(packageToGuard)
                advance()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                prompting = false
            }
        }
        val label = graph.apps.findByPackage(packageToGuard)?.label ?: "app"
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock $label")
            .setAllowedAuthenticators(BIOMETRIC_WEAK or DEVICE_CREDENTIAL)
            .build()
        BiometricPrompt(this, ContextCompat.getMainExecutor(this), callback).authenticate(info)
    }

    private fun advance() {
        lifecycleScope.launch {
            val pair = launchKey?.let { graph.store.current().pairOf(it) }
            val names = (listOf(packageToGuard) + pair?.members.orEmpty().map(::packageOf)).distinct()
            for (name in names) {
                val next = graph.guard.check(name)
                if (next == Verdict.Allow) continue
                packageToGuard = name
                verdict = next
                if (next == Verdict.NeedsUnlock) authenticate()
                return@launch
            }
            openingPair = pair != null
            if (pair != null) graph.openPair(this@GuardActivity, pair) else launchKey?.let(graph.apps::find)?.let { graph.apps.launch(it, null, null) }
            finishAndRemoveTask()
        }
    }

    private fun leave() {
        startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        finishAndRemoveTask()
    }

    companion object {
        private const val EXTRA_PACKAGE = "package"
        private const val EXTRA_VERDICT = "verdict"
        private const val EXTRA_KEY = "key"

        fun show(context: Context, packageName: String, verdict: Verdict, launchKey: String?) {
            context.startActivity(
                Intent(context, GuardActivity::class.java)
                    .putExtra(EXTRA_PACKAGE, packageName)
                    .putExtra(EXTRA_VERDICT, verdict.ordinal)
                    .putExtra(EXTRA_KEY, launchKey)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION),
            )
        }
    }
}

@Composable
private fun GuardScreen(
    entry: AppEntry?,
    verdict: Verdict,
    used: Long,
    wait: Int,
    secure: Boolean,
    onOpen: () -> Unit,
    onUnlock: () -> Unit,
    onExtend: () -> Unit,
    onEndFocus: () -> Unit,
    onLeave: () -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val label = entry?.label ?: "This app"
    var left by remember(entry?.key, verdict) { mutableIntStateOf(wait) }
    LaunchedEffect(entry?.key, verdict) {
        while (verdict == Verdict.Pause && left > 0) {
            delay(1_000)
            left--
        }
    }
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding(), Alignment.Center) {
        Column(
            Modifier.widthIn(max = 360.dp).fillMaxWidth().padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            entry?.let { AppIcon(it, 72.dp, iconPack = null, style = if (verdict == Verdict.NeedsUnlock) IconStyle.Colour else IconStyle.Grey) }
            Text(
                when (verdict) {
                    Verdict.OutsideFocus -> "$label is paused while you focus"
                    Verdict.LimitReached -> "You've reached today's limit for $label"
                    Verdict.Pause -> "Do you want to open $label?"
                    else -> "$label is locked"
                },
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
            )
            if (verdict == Verdict.LimitReached || verdict == Verdict.Pause && used >= 60_000) {
                Text("${formatDuration(used)} used today", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            when {
                verdict == Verdict.OutsideFocus -> {
                    Button(onLeave, Modifier.fillMaxWidth()) { Text("Stay focused") }
                    TextButton(onEndFocus) { Text("End focus") }
                }
                verdict == Verdict.LimitReached -> {
                    Button(onLeave, Modifier.fillMaxWidth()) { Text("Go home") }
                    TextButton(onExtend) { Text("5 more minutes") }
                }
                verdict == Verdict.Pause -> {
                    Button(onLeave, Modifier.fillMaxWidth()) { Text("Not now") }
                    TextButton(onOpen, enabled = left <= 0) { Text(if (left > 0) "Open in $left" else "Open $label") }
                }
                secure -> {
                    Button(onUnlock, Modifier.fillMaxWidth()) { Text("Unlock") }
                    TextButton(onLeave) { Text("Go home") }
                }
                else -> {
                    Text(
                        "Set a screen lock on this device to open locked apps.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Button({ context.startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS)) }, Modifier.fillMaxWidth()) { Text("Open security settings") }
                    TextButton(onLeave) { Text("Go home") }
                }
            }
        }
    }
}
