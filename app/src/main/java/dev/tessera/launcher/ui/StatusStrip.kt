package dev.tessera.launcher.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.BatteryManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun StatusStrip(height: Dp, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var level by remember { mutableIntStateOf(-1) }
    var charging by remember { mutableStateOf(false) }
    var wifi by remember { mutableStateOf(false) }
    DisposableEffect(context) {
        val battery = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) * 100 / intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
                charging = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
            }
        }
        val network = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                wifi = capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
            }

            override fun onLost(network: Network) {
                wifi = false
            }
        }
        val connectivity = context.getSystemService(ConnectivityManager::class.java)
        context.registerReceiver(battery, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        runCatching { connectivity.registerDefaultNetworkCallback(network) }
        onDispose {
            context.unregisterReceiver(battery)
            runCatching { connectivity.unregisterNetworkCallback(network) }
        }
    }
    val ink = MaterialTheme.colorScheme.onBackground
    Row(modifier.fillMaxWidth().height(height).padding(horizontal = 24.dp), Arrangement.spacedBy(4.dp, Alignment.End), Alignment.CenterVertically) {
        if (wifi) Icon(Icons.Rounded.Wifi, "Wi-Fi connected", Modifier.size(16.dp), tint = ink)
        if (level >= 0) {
            Icon(if (charging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryFull, if (charging) "Charging" else "Battery", Modifier.size(16.dp), tint = ink)
            Text("$level%", style = MaterialTheme.typography.labelMedium, color = ink)
        }
    }
}
