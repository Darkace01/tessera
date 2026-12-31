package dev.tessera.launcher.guard

import android.annotation.SuppressLint
import android.content.Context

@SuppressLint("WrongConstant", "PrivateApi")
fun openShade(context: Context): Boolean = GuardService.openShade() || runCatching {
    Class.forName("android.app.StatusBarManager").getMethod("expandNotificationsPanel").invoke(context.getSystemService("statusbar"))
}.isSuccess
