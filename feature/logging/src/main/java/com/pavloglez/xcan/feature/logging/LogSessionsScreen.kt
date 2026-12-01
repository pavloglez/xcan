package com.pavloglez.xcan.feature.logging

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pavloglez.xcan.core.model.LogSession
import com.pavloglez.xcan.core.ui.R
import com.pavloglez.xcan.core.ui.components.ChassisPanel
import com.pavloglez.xcan.core.ui.components.HwToastBanner
import com.pavloglez.xcan.core.ui.components.ModuleHeader
import com.pavloglez.xcan.core.ui.components.StatusPill
import com.pavloglez.xcan.core.ui.components.TactileHoldKey
import com.pavloglez.xcan.core.ui.components.TactileKey
import com.pavloglez.xcan.core.ui.components.TactileKeyVariant
import com.pavloglez.xcan.core.ui.components.bounceClick
import com.pavloglez.xcan.core.ui.components.rememberReducedMotion
import com.pavloglez.xcan.core.ui.components.staggerEnter
import com.pavloglez.xcan.core.ui.theme.Chalk
import com.pavloglez.xcan.core.ui.theme.ChassisLowest
import com.pavloglez.xcan.core.ui.theme.ChassisSurface
import com.pavloglez.xcan.core.ui.theme.RacingGreen
import com.pavloglez.xcan.core.ui.theme.SubGridText
import com.pavloglez.xcan.core.ui.theme.TelemetryType
import com.pavloglez.xcan.core.ui.theme.Vermilion
import com.pavloglez.xcan.core.ui.theme.XCanSprings
import com.pavloglez.xcan.core.ui.theme.XCanTokens
import com.pavloglez.xcan.feature.logging.presentation.LogSessionsIntent
import com.pavloglez.xcan.feature.logging.presentation.LogSessionsState
import com.pavloglez.xcan.feature.logging.presentation.LogSessionsViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LogSessionsRoute(
    onSessionClick: (String) -> Unit,
    viewModel: LogSessionsViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LogSessionsScreen(
        state = state,
        onSessionClick = onSessionClick,
        onDeleteSession = { viewModel.onIntent(LogSessionsIntent.DeleteSession(it)) },
        onUndoDelete = { viewModel.onIntent(LogSessionsIntent.UndoDeleteSession) },
        onConfirmDeleteAll = { viewModel.onIntent(LogSessionsIntent.ConfirmDeleteAll) }
    )
}

@Composable
fun LogSessionsScreen(
    state: LogSessionsState,
    onSessionClick: (String) -> Unit,
    onDeleteSession: (LogSession) -> Unit,
    onConfirmDeleteAll: () -> Unit,
    modifier: Modifier = Modifier,
    onUndoDelete: () -> Unit = {}
) {
    var confirmClearAll by remember { mutableStateOf(false) }
    val reducedMotion = rememberReducedMotion()
    val dateFormat = remember { SimpleDateFormat("MMM dd, yyyy · HH:mm", Locale.US) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ChassisSurface)
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                horizontal = XCanTokens.ScreenMargin,
                vertical = XCanTokens.SpaceMd
            ),
            verticalArrangement = Arrangement.spacedBy(XCanTokens.GridGutter)
        ) {
            item(key = "logs_header") {
                Column(verticalArrangement = Arrangement.spacedBy(XCanTokens.GridGutter)) {
                    ChassisPanel(showCrosshairs = true, modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            ModuleHeader(
                                indexTag = "[ARCHIVE]",
                                title = "TELEMETRY LOG REGISTRY",
                                trailingText = "${state.sessions.size} SESSIONS"
                            )
                            if (state.sessions.isNotEmpty()) {
                                TactileKey(
                                    label = "PURGE ALL SESSIONS",
                                    icon = Icons.Filled.DeleteForever,
                                    variant = TactileKeyVariant.VERMILION,
                                    compact = true,
                                    testTag = "btn_purge_all_sessions",
                                    onClick = { confirmClearAll = true },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = confirmClearAll,
                        enter = if (reducedMotion) fadeIn() else expandVertically(XCanSprings.defaultUi()) + fadeIn(XCanSprings.defaultUi()),
                        exit = if (reducedMotion) fadeOut() else shrinkVertically(XCanSprings.defaultUi()) + fadeOut()
                    ) {
                        ChassisPanel(
                            inverted = true,
                            accentBorderColor = Vermilion,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                ModuleHeader(
                                    indexTag = "[!]",
                                    title = stringResource(R.string.dialog_title_delete_all_sessions),
                                    inverted = true
                                )
                                Text(
                                    text = stringResource(R.string.dialog_message_delete_all_sessions),
                                    style = TelemetryType.BodySm,
                                    color = ChassisLowest
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TactileKey(
                                        label = "CANCEL",
                                        onClick = { confirmClearAll = false },
                                        modifier = Modifier.weight(1f)
                                    )
                                    TactileHoldKey(
                                        label = "HOLD TO PURGE",
                                        holdLabel = "PURGING...",
                                        variant = TactileKeyVariant.VERMILION,
                                        testTag = "btn_confirm_purge_sessions",
                                        onHoldComplete = {
                                            confirmClearAll = false
                                            onConfirmDeleteAll()
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (!state.isLoading && state.sessions.isEmpty()) {
                item(key = "empty_logs") {
                    ChassisPanel(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            ModuleHeader(indexTag = "[00]", title = "NO SESSIONS RECORDED")
                            Text(
                                text = "Use [REC LOG] on Live Dash to capture high-frequency OBD-II telemetry.",
                                style = TelemetryType.BodyMd,
                                color = SubGridText
                            )
                        }
                    }
                }
            } else {
                itemsIndexed(state.sessions, key = { _, s -> s.id }) { idx, session ->
                    val durationSec = session.endTimeMs?.let { ((it - session.startTimeMs).coerceAtLeast(0L)) / 1000f }
                    ChassisPanel(
                        modifier = Modifier
                            .fillMaxWidth()
                            .staggerEnter(idx)
                            .bounceClick(
                                role = Role.Button,
                                onClick = { onSessionClick(session.id) }
                            )
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = String.format(Locale.US, "#%03d", state.sessions.size - idx),
                                        style = TelemetryType.LabelMd,
                                        color = Vermilion
                                    )
                                    Text(
                                        text = session.carLabel.uppercase(),
                                        style = TelemetryType.HeadlineMd,
                                        color = Chalk
                                    )
                                }
                                Text(
                                    text = dateFormat.format(Date(session.startTimeMs)).uppercase(),
                                    style = TelemetryType.LabelSm,
                                    color = SubGridText
                                )
                                StatusPill(
                                    label = if (durationSec != null) {
                                        String.format(Locale.US, "%.1f SEC CAPTURED", durationSec)
                                    } else {
                                        "ACTIVE RECORDING"
                                    },
                                    dotColor = if (durationSec == null) Vermilion else RacingGreen
                                )
                            }
                            TactileKey(
                                label = "DEL",
                                icon = Icons.Filled.Delete,
                                compact = true,
                                testTag = "btn_delete_session_${session.id}",
                                onClick = { onDeleteSession(session) }
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(64.dp)) }
        }

        val pending = state.pendingDeleteSession
        HwToastBanner(
            visible = pending != null,
            message = pending?.let { "SESSION REMOVED · ${it.carLabel.uppercase()}" }.orEmpty(),
            actionLabel = "UNDO",
            onAction = onUndoDelete,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = XCanTokens.ScreenMargin, vertical = 12.dp)
        )
    }
}
