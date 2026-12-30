package dev.tessera.launcher.ui

import android.appwidget.AppWidgetProviderInfo
import android.content.Intent
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Rect
import dev.tessera.launcher.data.AppEntry
import dev.tessera.launcher.data.LauncherState

interface Actions {
    fun launch(entry: AppEntry, bounds: Rect? = null)
    fun open(intent: Intent): Boolean
    fun edit(change: (LauncherState) -> LauncherState)
    fun authenticate(title: String, onSuccess: () -> Unit)
    fun requestPermission(permission: String)
    fun addWidget(info: AppWidgetProviderInfo)
    fun becomeDefault()
    fun isDefault(): Boolean
    fun message(text: String)
}

val LocalWallpaperVisible = staticCompositionLocalOf { false }

val LocalActions = staticCompositionLocalOf<Actions> { error("Actions missing") }

enum class Overlay { None, Search, Settings, Focus, Hidden, Dock, All, Usage, Note, Drawers, Cards }
