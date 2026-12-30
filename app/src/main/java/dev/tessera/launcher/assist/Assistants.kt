package dev.tessera.launcher.assist

import android.app.SearchManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings

data class Assistant(val packageName: String, val label: String, val isDefault: Boolean, val takesText: Boolean)

class Assistants(private val context: Context) {
    private val manager = context.packageManager

    fun installed(): List<Assistant> {
        val default = defaultPackage()
        return (listOfNotNull(default) + KNOWN).distinct().mapNotNull { name ->
            val label = runCatching { manager.getApplicationLabel(manager.getApplicationInfo(name, 0)).toString() }.getOrNull() ?: return@mapNotNull null
            Assistant(name, label, name == default, manager.resolveActivity(textIntent(name, "?"), PackageManager.MATCH_DEFAULT_ONLY) != null)
        }
    }

    fun textIntent(packageName: String, text: String): Intent = if (packageName == GOOGLE) {
        Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, text).setPackage(packageName)
    } else {
        Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text).setPackage(packageName)
    }

    fun openIntent(packageName: String): Intent? = manager.getLaunchIntentForPackage(packageName)

    private fun defaultPackage(): String? =
        runCatching { Settings.Secure.getString(context.contentResolver, "assistant") }.getOrNull()?.let(ComponentName::unflattenFromString)?.packageName
            ?: manager.resolveActivity(Intent(Intent.ACTION_ASSIST), PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName?.takeIf { it != "android" }

    private companion object {
        const val GOOGLE = "com.google.android.googlequicksearchbox"
        val KNOWN = listOf(
            "com.google.android.apps.bard",
            "com.openai.chatgpt",
            "com.anthropic.claude",
            "com.microsoft.copilot",
            "ai.perplexity.app.android",
            "ai.x.grok",
            "com.deepseek.chat",
            "com.samsung.android.bixby.agent",
            "com.amazon.dee.app",
        )
    }
}

fun List<Assistant>.pick(chosen: String?): Assistant? = firstOrNull { it.packageName == chosen } ?: firstOrNull { it.isDefault } ?: firstOrNull()
