package com.pavloglez.xcan.core.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.pavloglez.xcan.core.ui.theme.ChassisLowest
import com.pavloglez.xcan.core.ui.theme.ChassisLow
import com.pavloglez.xcan.core.ui.theme.GridGray
import com.pavloglez.xcan.core.ui.theme.TelemetryType
import com.pavloglez.xcan.core.ui.theme.Vermilion
import com.pavloglez.xcan.core.ui.theme.XCanTokens

@Composable
fun XCanCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(XCanTokens.CornerSmall),
        color = ChassisLow,
        border = BorderStroke(XCanTokens.BorderHairline, GridGray),
        content = content
    )
}

@Composable
fun XCanButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    text: String,
    enabled: Boolean = true
) {
    Button(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        shape = RoundedCornerShape(XCanTokens.CornerSmall),
        colors = ButtonDefaults.buttonColors(
            containerColor = Vermilion,
            contentColor = ChassisLowest,
            disabledContainerColor = Vermilion.copy(alpha = XCanTokens.ButtonDisabledAlpha),
            disabledContentColor = ChassisLowest.copy(alpha = XCanTokens.ButtonDisabledAlpha)
        ),
        contentPadding = PaddingValues(
            horizontal = XCanTokens.ButtonHorizontalPadding,
            vertical = XCanTokens.ButtonVerticalPadding
        )
    ) {
        Text(text = text.uppercase(), style = TelemetryType.LabelLg)
    }
}

@Composable
fun XCanDivider(
    modifier: Modifier = Modifier,
    color: Color = GridGray
) {
    HorizontalDivider(
        modifier = modifier,
        color = color,
        thickness = XCanTokens.DividerThickness
    )
}
