package dev.tessera.launcher.ui.touch

import android.content.Context
import android.media.AudioAttributes
import android.os.Build
import android.os.SystemClock
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.provider.Settings
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import kotlin.math.roundToInt

enum class Touch(val weight: Float, val millis: Long) {
    Step(0.65f, 14), Tap(0.85f, 22), Confirm(0.95f, 30), Reject(0.95f, 30), Hold(1f, 45)
}

fun touchScale(touch: Touch, strength: Float): Float = if (strength <= 0f) 0f else touch.weight * (0.4f + 0.6f * strength.coerceAtMost(1f))

class TouchGate(private val gap: Long = 35) {
    private var last = Long.MIN_VALUE / 2
    private var weight = 0f

    fun allows(touch: Touch, now: Long): Boolean {
        if (now - last < gap && touch.weight <= weight) return false
        last = now
        weight = touch.weight
        return true
    }
}

class Haptics(context: Context) : HapticFeedback {
    var strength = 0f

    private val vibrator = context.getSystemService(Vibrator::class.java)?.takeIf { it.hasVibrator() }
    private val rich = Build.VERSION.SDK_INT >= 30 &&
        vibrator?.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_TICK, VibrationEffect.Composition.PRIMITIVE_CLICK) == true
    private val gate = TouchGate()

    fun play(touch: Touch, strength: Float = this.strength) {
        val motor = vibrator ?: return
        val scale = touchScale(touch, strength)
        if (scale == 0f || !gate.allows(touch, SystemClock.uptimeMillis())) return
        val effect = effect(motor, touch, scale)
        runCatching {
            if (Build.VERSION.SDK_INT >= 33) {
                motor.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH))
            } else {
                @Suppress("DEPRECATION")
                motor.vibrate(effect, AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).build())
            }
        }
    }

    private fun effect(motor: Vibrator, touch: Touch, scale: Float): VibrationEffect {
        if (rich && Build.VERSION.SDK_INT >= 30) {
            val primitive = if (touch == Touch.Step) VibrationEffect.Composition.PRIMITIVE_TICK else VibrationEffect.Composition.PRIMITIVE_CLICK
            val composition = VibrationEffect.startComposition().addPrimitive(primitive, scale)
            if (touch == Touch.Reject) composition.addPrimitive(primitive, scale, REJECT_GAP.toInt())
            return composition.compose()
        }
        val graded = motor.hasAmplitudeControl()
        val amplitude = if (graded) (scale * 255).roundToInt().coerceIn(1, 255) else VibrationEffect.DEFAULT_AMPLITUDE
        val millis = if (graded) touch.millis else (touch.millis * (0.6f + scale)).toLong()
        return if (touch == Touch.Reject) {
            VibrationEffect.createWaveform(longArrayOf(0, millis, REJECT_GAP, millis), intArrayOf(0, amplitude, 0, amplitude), -1)
        } else {
            VibrationEffect.createOneShot(millis, amplitude)
        }
    }

    override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) = play(
        when (hapticFeedbackType) {
            HapticFeedbackType.LongPress -> Touch.Hold
            HapticFeedbackType.Confirm, HapticFeedbackType.GestureEnd, HapticFeedbackType.ToggleOn -> Touch.Confirm
            HapticFeedbackType.Reject -> Touch.Reject
            HapticFeedbackType.SegmentTick, HapticFeedbackType.SegmentFrequentTick, HapticFeedbackType.TextHandleMove -> Touch.Step
            else -> Touch.Tap
        },
    )

    companion object {
        private const val REJECT_GAP = 70L

        fun available(context: Context) = context.getSystemService(Vibrator::class.java)?.hasVibrator() == true

        fun blockedBySystem(context: Context) = Settings.System.getInt(context.contentResolver, "haptic_feedback_enabled", 1) == 0
    }
}

val LocalTouch = staticCompositionLocalOf<Haptics?> { null }
