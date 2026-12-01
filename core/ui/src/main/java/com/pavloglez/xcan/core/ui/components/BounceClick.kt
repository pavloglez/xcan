package com.pavloglez.xcan.core.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import com.pavloglez.xcan.core.ui.theme.XCanSprings

fun Modifier.bounceClick(
    enabled: Boolean = true,
    role: Role? = null,
    enforceMinTouchSize: Boolean = true,
    onClick: () -> Unit
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val reducedMotion = rememberReducedMotion()
    val haptics = rememberXCanHaptics()

    var wasPressed by remember { mutableStateOf(false) }
    SideEffect {
        if (isPressed && !wasPressed && enabled) {
            haptics.tick()
        }
        wasPressed = isPressed
    }

    val scale by animateFloatAsState(
        targetValue = if (isPressed && !reducedMotion) 0.97f else 1f,
        animationSpec = if (reducedMotion) snap() else XCanSprings.keyPress(),
        label = "bounceClickScale"
    )

    val alpha by animateFloatAsState(
        targetValue = if (isPressed) 0.85f else 1f,
        animationSpec = XCanSprings.keyPress(),
        label = "bounceClickAlpha"
    )

    this
        .let { if (enforceMinTouchSize) it.minimumInteractiveComponentSize() else it }
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
            this.alpha = alpha
        }
        .clickable(
            interactionSource = interactionSource,
            indication = LocalIndication.current,
            enabled = enabled,
            role = role,
            onClick = onClick
        )
}

fun Modifier.pressBounce(
    interactionSource: InteractionSource
): Modifier = composed {
    val isPressed by interactionSource.collectIsPressedAsState()
    val reducedMotion = rememberReducedMotion()
    val haptics = rememberXCanHaptics()

    var wasPressed by remember { mutableStateOf(false) }
    SideEffect {
        if (isPressed && !wasPressed) {
            haptics.tick()
        }
        wasPressed = isPressed
    }

    val scale by animateFloatAsState(
        targetValue = if (isPressed && !reducedMotion) 0.97f else 1f,
        animationSpec = if (reducedMotion) snap() else XCanSprings.keyPress(),
        label = "pressBounceScale"
    )

    val alpha by animateFloatAsState(
        targetValue = if (isPressed) 0.85f else 1f,
        animationSpec = XCanSprings.keyPress(),
        label = "pressBounceAlpha"
    )

    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
        this.alpha = alpha
    }
}
