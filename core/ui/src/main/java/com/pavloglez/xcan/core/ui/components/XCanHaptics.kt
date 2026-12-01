package com.pavloglez.xcan.core.ui.components

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalView

/**
 * Same-frame multimodal haptic feedback dispatcher aligned with Apple Audio-Haptic Harmony rules.
 * Uses Android View.performHapticFeedback directly on the causal frame without coroutine lag.
 */
@Stable
class XCanHaptics(
    private val view: View?,
    private val enabled: Boolean
) {
    /** Crisp mechanical detent on pointer-down (buttons, tabs, toggles). */
    fun tick() {
        if (!enabled) return
        view?.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }

    /** Subtle high-frequency detent while scrubbing oscilloscope samples or stepped values. */
    fun segmentTick() {
        if (!enabled) return
        val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            HapticFeedbackConstants.SEGMENT_FREQUENT_TICK
        } else {
            HapticFeedbackConstants.CLOCK_TICK
        }
        view?.performHapticFeedback(constant)
    }

    /** Meaningful action completion (lap split, hold-to-purge commit, record start). */
    fun confirm() {
        if (!enabled) return
        view?.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
    }

    /** Warning or rejected action (interlock block, hazard warning). */
    fun reject() {
        if (!enabled) return
        view?.performHapticFeedback(HapticFeedbackConstants.REJECT)
    }
}

@Composable
fun rememberXCanHaptics(): XCanHaptics {
    val isInspection = LocalInspectionMode.current
    val view = if (isInspection) null else LocalView.current
    return remember(view, isInspection) {
        XCanHaptics(view = view, enabled = !isInspection)
    }
}
