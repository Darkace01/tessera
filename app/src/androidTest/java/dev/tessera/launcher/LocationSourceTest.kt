package dev.tessera.launcher

import android.Manifest
import android.location.LocationManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.tessera.launcher.weather.LocationSource
import java.util.concurrent.ConcurrentLinkedQueue
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LocationSourceTest {
    @Test
    fun cancellingARequestAsItStartsIsSafe() = runBlocking {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        instrumentation.uiAutomation.grantRuntimePermission(context.packageName, Manifest.permission.ACCESS_COARSE_LOCATION)
        val source = LocationSource(context)
        assertTrue(source.allowed())

        val failures = ConcurrentLinkedQueue<String>()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO + CoroutineExceptionHandler { _, e -> failures += e.toString() })
        repeat(5_000) { round ->
            val job = scope.launch { source.locate(LocationManager.NETWORK_PROVIDER) }
            val until = System.nanoTime() + round % 250 * 1_000L
            while (System.nanoTime() < until) Unit
            job.cancel()
            job.join()
        }

        assertEquals(emptyMap<String, Int>(), failures.groupingBy { it }.eachCount())
    }
}
