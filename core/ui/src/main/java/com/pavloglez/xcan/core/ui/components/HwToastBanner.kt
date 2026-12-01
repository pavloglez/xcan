package com.pavloglez.xcan.core.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.pavloglez.xcan.core.ui.theme.Chalk
import com.pavloglez.xcan.core.ui.theme.ChassisHigh
import com.pavloglez.xcan.core.ui.theme.TelemetryType
import com.pavloglez.xcan.core.ui.theme.Vermilion
import com.pavloglez.xcan.core.ui.theme.XCanSprings
import com.pavloglez.xcan.core.ui.theme.XCanTokens

/**
 * Zero-Glass machined hardware notification & undo banner replacing generic Android Toasts.
 */
@Composable
fun HwToastBanner(
    visible: Boolean,
    message: String,
    modifier: Modifier = Modifier,
    accentColor: Color = Vermilion,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    onDismiss: (() -> Unit)? = null
) {
    val reducedMotion = rememberReducedMotion()
    val enterTransition = if (reducedMotion) {
        fadeIn()
    } else {
        slideInVertically(
            animationSpec = XCanSprings.defaultUi(visibilityThreshold = IntOffset(1, 1)),
            initialOffsetY = { it / 2 }
        ) + fadeIn(animationSpec = XCanSprings.defaultUi())
    }
    val exitTransition = if (reducedMotion) {
        fadeOut()
    } else {
        slideOutVertically(
            animationSpec = XCanSprings.defaultUi(visibilityThreshold = IntOffset(1, 1)),
            targetOffsetY = { it / 2 }
        ) + fadeOut(animationSpec = XCanSprings.defaultUi())
    }

    AnimatedVisibility(
        visible = visible && message.isNotBlank(),
        enter = enterTransition,
        exit = exitTransition,
        modifier = modifier
    ) {
        val shape = RoundedCornerShape(XCanTokens.CornerSmall)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("hw_toast_banner")
                .semantics { liveRegion = LiveRegionMode.Polite }
                .clip(shape)
                .background(ChassisHigh)
                .border(XCanTokens.BorderHairline, accentColor, shape)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(RoundedCornerShape(1.dp))
                        .background(accentColor)
                )
                Text(
                    text = message,
                    style = TelemetryType.BodyMd,
                    color = Chalk
                )
            }

            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.width(8.dp))
                TactileKey(
                    label = actionLabel,
                    variant = TactileKeyVariant.CHALK,
                    compact = true,
                    testTag = "btn_banner_action",
                    onClick = onAction
                )
            } else if (onDismiss != null) {
                Spacer(modifier = Modifier.width(8.dp))
                TactileKey(
                    label = "OK",
                    compact = true,
                    onClick = onDismiss
                )
            }
        }
    }
}
