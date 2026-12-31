package dev.tessera.launcher

import android.app.AlarmManager
import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Handler
import android.os.Looper
import dev.tessera.launcher.apps.AppRepository
import dev.tessera.launcher.apps.IconLoader
import dev.tessera.launcher.assist.Assistants
import dev.tessera.launcher.calendar.CalendarRepository
import dev.tessera.launcher.data.Backdrops
import dev.tessera.launcher.data.PinnedShortcut
import dev.tessera.launcher.data.StateStore
import dev.tessera.launcher.data.applySortRules
import dev.tessera.launcher.data.reconcile
import dev.tessera.launcher.data.seedDock
import dev.tessera.launcher.data.togglePin
import dev.tessera.launcher.feeds.FeedRepository
import dev.tessera.launcher.guard.Guard
import dev.tessera.launcher.media.MediaRepository
import dev.tessera.launcher.notify.Alerts
import dev.tessera.launcher.notify.AutoReply
import dev.tessera.launcher.notify.NotificationHub
import dev.tessera.launcher.search.ContactsSource
import dev.tessera.launcher.ui.cards.NoteFields
import dev.tessera.launcher.usage.UsageRepository
import dev.tessera.launcher.weather.LocationSource
import dev.tessera.launcher.weather.WeatherRepository
import dev.tessera.launcher.widgets.WidgetController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class TesseraApp : Application() {
    lateinit var graph: Graph
        private set

    override fun onCreate() {
        super.onCreate()
        graph = Graph(this)
        graph.start()
    }
}

class Graph(private val app: Application) {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val store = StateStore(app, scope)
    val apps = AppRepository(app, scope)
    val icons = IconLoader(app)
    val usage = UsageRepository(app, scope)
    val hub = NotificationHub(app)
    val autoReply = AutoReply(app, store, hub, scope)
    val alerts = Alerts(app)
    val notes = NoteFields()
    val assistants = Assistants(app)
    val guard = Guard(app, store, usage)
    val widgets by lazy { WidgetController(app) }
    val media by lazy { MediaRepository(app, hub) }
    val location by lazy { LocationSource(app) }
    val weather by lazy { WeatherRepository(app) }
    val calendar by lazy { CalendarRepository(app) }
    val feeds by lazy { FeedRepository(app) }
    val backdrops by lazy { Backdrops(app) }
    val contacts by lazy { ContactsSource(app) }

    fun start() {
        apps.start(onRemoved = store::forget, onChanged = icons::evict)
        scope.launch {
            store.current()
            apps.installed.collectLatest { list ->
                if (apps.fresh) store.updateNow { it.applySortRules(apps.previous, list).reconcile(list).seedDock { apps.dockDefaults(list) } }
            }
        }
        scope.launch {
            combine(store.state.filterNotNull().map { it.settings.goalMinutes }.distinctUntilChanged(), usage.today) { goal, used -> goal to used.values.sum() }
                .collect { (goal, used) -> alerts.checkGoal(used, goal) }
        }
        scope.launch {
            store.state.filterNotNull().map { it.timer.endsAt }.distinctUntilChanged().collect(::scheduleTimer)
        }
        app.registerReceiver(
            object : BroadcastReceiver() {
                override fun onReceive(context: Context, intent: Intent) {
                    guard.lockAll()
                    scope.launch { store.saveSnapshot() }
                }
            },
            IntentFilter(Intent.ACTION_SCREEN_OFF),
        )
    }

    fun togglePin(pin: PinnedShortcut) {
        scope.launch {
            val next = store.updateNow { it.togglePin(pin) }
            apps.keepPinned(pin.packageName, pin.userSerial, next.shortcuts)
        }
    }

    private val timerDone = AlarmManager.OnAlarmListener {
        scope.launch {
            val next = store.updateNow { it.copy(timer = it.timer.advance(System.currentTimeMillis())) }.timer
            alerts.timer(next.resting)
        }
    }

    private fun scheduleTimer(endsAt: Long) {
        val alarms = app.getSystemService(AlarmManager::class.java)
        alarms.cancel(timerDone)
        if (endsAt > 0) alarms.setExact(AlarmManager.RTC_WAKEUP, endsAt, "timer", timerDone, Handler(Looper.getMainLooper()))
    }
}

val Context.graph: Graph get() = (applicationContext as TesseraApp).graph
