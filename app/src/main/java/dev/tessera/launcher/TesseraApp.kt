package dev.tessera.launcher

import android.app.AlarmManager
import android.app.Activity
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
import dev.tessera.launcher.data.AppPair
import dev.tessera.launcher.data.Backdrops
import dev.tessera.launcher.data.BackupKeeper
import dev.tessera.launcher.data.PinnedShortcut
import dev.tessera.launcher.data.StateStore
import dev.tessera.launcher.data.TaskItem
import dev.tessera.launcher.data.applySortRules
import dev.tessera.launcher.data.dueTasks
import dev.tessera.launcher.data.markReminded
import dev.tessera.launcher.data.nextReminder
import dev.tessera.launcher.data.reconcile
import dev.tessera.launcher.data.recordLaunch
import dev.tessera.launcher.data.seedDock
import dev.tessera.launcher.data.togglePin
import dev.tessera.launcher.feeds.FeedRepository
import dev.tessera.launcher.guard.Guard
import dev.tessera.launcher.media.MediaRepository
import dev.tessera.launcher.notify.Alerts
import dev.tessera.launcher.notify.AutoReply
import dev.tessera.launcher.notify.NotificationHub
import dev.tessera.launcher.notify.ReminderReceiver
import dev.tessera.launcher.search.ContactsSource
import dev.tessera.launcher.ui.cards.NoteFields
import dev.tessera.launcher.usage.UsageRepository
import dev.tessera.launcher.weather.LocationSource
import dev.tessera.launcher.weather.WeatherRepository
import dev.tessera.launcher.widgets.WidgetController
import java.time.LocalTime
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
    val backups = BackupKeeper(app, store)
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
        scope.launch {
            store.state.filterNotNull().map { it.nextReminder() }.distinctUntilChanged().collect(::scheduleReminder)
        }
        app.registerReceiver(
            object : BroadcastReceiver() {
                override fun onReceive(context: Context, intent: Intent) {
                    guard.lockAll()
                    scope.launch {
                        keepFocusLog()
                        store.saveSnapshot()
                        backups.saveIfDue()
                    }
                }
            },
            IntentFilter(Intent.ACTION_SCREEN_OFF),
        )
    }

    suspend fun openPair(host: Activity, pair: AppPair) {
        val first = apps.find(pair.first) ?: return
        val second = apps.find(pair.second) ?: return
        if (apps.launchPair(host, first, second)) store.update { it.recordLaunch(pair.key, LocalTime.now().hour) }
    }

    suspend fun remind() {
        val now = System.currentTimeMillis()
        var due = emptyList<TaskItem>()
        store.updateNow { state ->
            due = state.dueTasks(now)
            state.markReminded(now)
        }
        due.forEach(alerts::task)
    }

    private val reminderDue = AlarmManager.OnAlarmListener { scope.launch { remind() } }

    private fun scheduleReminder(at: Long) {
        val alarms = app.getSystemService(AlarmManager::class.java)
        val backstop = ReminderReceiver.due(app)
        alarms.cancel(reminderDue)
        alarms.cancel(backstop)
        if (at <= 0) return
        alarms.setExact(AlarmManager.RTC_WAKEUP, at, "reminder", reminderDue, Handler(Looper.getMainLooper()))
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, backstop)
    }

    private suspend fun keepFocusLog() {
        val now = System.currentTimeMillis()
        if (now - store.current().focus.loggedUntil !in 0..DAY) store.updateNow { it.copy(focus = it.focus.settle(now)) }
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

private const val DAY = 86_400_000L

val Context.graph: Graph get() = (applicationContext as TesseraApp).graph
