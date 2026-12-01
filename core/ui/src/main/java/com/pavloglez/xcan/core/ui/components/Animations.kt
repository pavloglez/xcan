package com.pavloglez.xcan.core.ui.components

import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import com.pavloglez.xcan.core.ui.theme.XCanSprings
import com.pavloglez.xcan.core.ui.theme.XCanTokens
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun rememberReducedMotion(): Boolean {
    if (LocalInspectionMode.current) return true
    val context = LocalContext.current

    fun readReduced(): Boolean {
        val scale = runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            )
        }.getOrDefault(1f)
        return scale == 0f
    }

    var isReduced by remember(context) { mutableStateOf(readReduced()) }

    DisposableEffect(context) {
        val uri = runCatching {
            Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE)
        }.getOrNull()
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                isReduced = readReduced()
            }
        }
        if (uri != null) {
            runCatching {
                context.contentResolver.registerContentObserver(uri, false, observer)
            }
        }
        onDispose {
            runCatching {
                context.contentResolver.unregisterContentObserver(observer)
            }
        }
    }

    return isReduced
}

fun Modifier.staggerEnter(
    index: Int,
    baseDelay: Int = XCanTokens.StaggerDelay,
    initialOffsetY: Float = XCanTokens.StaggerOffsetPx,
    enabled: Boolean = true
): Modifier = composed {
    val reducedMotion = rememberReducedMotion()
    var hasAnimated by rememberSaveable(index) { mutableStateOf(false) }

    // Never blank or delay items recycled during LazyColumn scrolling beyond the initial viewport.
    if (!enabled || reducedMotion || hasAnimated || index >= 8) {
        return@composed this
    }

    val alpha = remember { Animatable(0f) }
    val translationYPx = remember { Animatable(initialOffsetY) }
    val clampedDelay = (index.coerceAtMost(6)) * baseDelay

    LaunchedEffect(index) {
        if (clampedDelay > 0) {
            delay(clampedDelay.toLong())
        }
        val alphaJob = launch {
            alpha.animateTo(
                targetValue = 1f,
                animationSpec = XCanSprings.defaultUi()
            )
        }
        val moveJob = launch {
            translationYPx.animateTo(
                targetValue = 0f,
                animationSpec = XCanSprings.defaultUi()
            )
        }
        alphaJob.join()
        moveJob.join()
        hasAnimated = true
    }

    this.graphicsLayer {
        this.alpha = alpha.value
        this.translationY = translationYPx.value
    }
}
