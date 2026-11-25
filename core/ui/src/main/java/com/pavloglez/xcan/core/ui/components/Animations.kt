package com.pavloglez.xcan.core.ui.components

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import com.pavloglez.xcan.core.ui.theme.XCanEasing
import com.pavloglez.xcan.core.ui.theme.XCanTokens

@Composable
fun rememberReducedMotion(): Boolean {
    if (LocalInspectionMode.current) return true
    val context = LocalContext.current
    return remember(context) {
        val scale = runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            )
        }.getOrDefault(1f)
        scale == 0f
    }
}

fun Modifier.staggerEnter(
    index: Int,
    baseDelay: Int = XCanTokens.StaggerDelay,
    duration: Int = XCanTokens.DurationStandard,
    initialOffsetY: Float = XCanTokens.StaggerOffsetPx
): Modifier = composed {
    val reducedMotion = rememberReducedMotion()
    if (reducedMotion) return@composed this

    val alpha = remember { Animatable(0f) }
    val translationYPx = remember { Animatable(initialOffsetY) }
    val clampedDelay = (index.coerceAtMost(6)) * baseDelay

    LaunchedEffect(Unit) {
        alpha.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = duration,
                delayMillis = clampedDelay,
                easing = XCanEasing.EaseOut
            )
        )
    }

    LaunchedEffect(Unit) {
        translationYPx.animateTo(
            targetValue = 0f,
            animationSpec = tween(
                durationMillis = duration,
                delayMillis = clampedDelay,
                easing = XCanEasing.EaseOut
            )
        )
    }

    this.graphicsLayer {
        this.alpha = alpha.value
        this.translationY = translationYPx.value
    }
}
