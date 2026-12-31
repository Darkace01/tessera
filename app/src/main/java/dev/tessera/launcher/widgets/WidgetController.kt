package dev.tessera.launcher.widgets

import android.app.Activity
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.util.SizeF
import android.widget.RemoteViews
import androidx.core.graphics.drawable.toBitmap
import kotlin.math.ceil
import dev.tessera.launcher.data.Card

fun widgetName(app: String, label: String): String? {
    val name = label.trim()
    val rest = if (name.startsWith(app, true)) name.drop(app.length) else return name.ifEmpty { null }
    if (rest.firstOrNull()?.isLetterOrDigit() == true) return name
    return rest.trim { it.isWhitespace() || it in "-–—:|" }.ifEmpty { null }
}

fun previewLength(least: Float, cells: Int, cell: Int, gap: Int): Int {
    val filled = if (cells > 0) cells else ceil((least + gap) / cell).toInt().coerceAtLeast(1)
    return maxOf(ceil(least).toInt(), filled * cell - gap)
}

class WidgetController(private val context: Context) {
    private val manager = AppWidgetManager.getInstance(context)
    private val host = AppWidgetHost(context, HOST_ID)

    fun startListening() {
        runCatching { host.startListening() }
    }

    fun stopListening() {
        runCatching { host.stopListening() }
    }

    fun providers(): List<AppWidgetProviderInfo> = manager.installedProviders
        .filter { it.widgetCategory and AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN != 0 }
        .sortedWith(compareBy({ appLabel(it).lowercase() }, { it.loadLabel(context.packageManager).lowercase() }))

    fun appLabel(info: AppWidgetProviderInfo): String = runCatching {
        context.packageManager.getApplicationLabel(context.packageManager.getApplicationInfo(info.provider.packageName, 0)).toString()
    }.getOrDefault(info.provider.packageName)

    fun allocate() = host.allocateAppWidgetId()

    private var trusted = false

    fun bind(id: Int, info: AppWidgetProviderInfo) = manager.bindAppWidgetIdIfAllowed(id, info.profile, info.provider, null)

    fun sample(): AppWidgetProviderInfo? = manager.installedProviders
        .filter { it.widgetCategory and AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN != 0 && it.profile == Process.myUserHandle() }
        .minByOrNull { if (it.configure == null) 0 else 1 }

    fun allowed(): Boolean {
        if (trusted) return true
        val sample = sample() ?: return true
        val id = allocate()
        trusted = runCatching { bind(id, sample) }.getOrDefault(false)
        delete(id)
        return trusted
    }

    fun bindIntent(id: Int, info: AppWidgetProviderInfo): Intent = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, info.profile)

    fun needsConfiguration(id: Int): Boolean {
        val info = info(id) ?: return false
        if (info.configure == null) return false
        val optional = Build.VERSION.SDK_INT >= 28 &&
            info.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_CONFIGURATION_OPTIONAL != 0 &&
            info.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_RECONFIGURABLE != 0
        return !optional
    }

    fun configure(activity: Activity, id: Int, requestCode: Int): Boolean = runCatching {
        host.startAppWidgetConfigureActivityForResult(activity, id, 0, requestCode, null)
    }.isSuccess

    fun info(id: Int): AppWidgetProviderInfo? = manager.getAppWidgetInfo(id)

    fun defaultHeight(id: Int): Int {
        val density = context.resources.displayMetrics.density
        val height = (info(id)?.minHeight ?: 0) / density
        return height.toInt().coerceIn(MIN_HEIGHT, 420)
    }

    fun previewSize(info: AppWidgetProviderInfo): Pair<Int, Int> {
        val density = context.resources.displayMetrics.density
        val across = if (Build.VERSION.SDK_INT >= 31) info.targetCellWidth else 0
        val down = if (Build.VERSION.SDK_INT >= 31) info.targetCellHeight else 0
        return previewLength(info.minWidth / density, across, 73, 16) to previewLength(info.minHeight / density, down, 118, 16)
    }

    fun previewView(info: AppWidgetProviderInfo): AppWidgetHostView? {
        val views = generatedPreview(info)
            ?: if (Build.VERSION.SDK_INT >= 31 && info.previewLayout != 0) RemoteViews(info.provider.packageName, info.previewLayout) else return null
        return runCatching {
            AppWidgetHostView(context).apply {
                setAppWidget(AppWidgetManager.INVALID_APPWIDGET_ID, info)
                updateAppWidget(views)
            }
        }.getOrNull()
    }

    private fun generatedPreview(info: AppWidgetProviderInfo): RemoteViews? {
        val home = AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN
        if (Build.VERSION.SDK_INT < 35 || info.generatedPreviewCategories and home == 0) return null
        return runCatching { manager.getWidgetPreview(info.provider, info.profile, home) }.getOrNull()
    }

    fun previewImage(info: AppWidgetProviderInfo): Bitmap? = runCatching {
        val picture = info.loadPreviewImage(context, 0) ?: info.loadIcon(context, 0) ?: return null
        val width = picture.intrinsicWidth.takeIf { it > 0 } ?: PREVIEW_PIXELS
        val height = picture.intrinsicHeight.takeIf { it > 0 } ?: PREVIEW_PIXELS
        val scale = minOf(1f, PREVIEW_PIXELS / maxOf(width, height).toFloat())
        picture.toBitmap((width * scale).toInt().coerceAtLeast(1), (height * scale).toInt().coerceAtLeast(1))
    }.getOrNull()

    fun createView(id: Int): AppWidgetHostView? {
        val info = info(id) ?: return null
        return runCatching { host.createView(context, id, info) }.getOrNull()
    }

    fun resize(view: AppWidgetHostView, widthDp: Int, heightDp: Int) {
        runCatching {
            if (Build.VERSION.SDK_INT >= 31) {
                view.updateAppWidgetSize(Bundle(), listOf(SizeF(widthDp.toFloat(), heightDp.toFloat())))
            } else {
                @Suppress("DEPRECATION")
                view.updateAppWidgetSize(null, widthDp, heightDp, widthDp, heightDp)
            }
        }
    }

    fun delete(id: Int) {
        runCatching { host.deleteAppWidgetId(id) }
    }

    fun deleteOrphans(cards: List<Card>, pending: Int?) {
        val used = cards.filterIsInstance<Card.Widget>().mapTo(HashSet()) { it.appWidgetId }
        host.appWidgetIds.filter { it !in used && it != pending }.forEach(::delete)
    }

    companion object {
        const val MIN_HEIGHT = 72
        const val MAX_HEIGHT = 720
        private const val PREVIEW_PIXELS = 900
        private const val HOST_ID = 1077
    }
}
