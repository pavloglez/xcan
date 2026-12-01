package com.pavloglez.xcan.feature.logging

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pavloglez.xcan.core.ui.components.ChassisPanel
import com.pavloglez.xcan.core.ui.components.GhostReadout
import com.pavloglez.xcan.core.ui.components.HwToastBanner
import com.pavloglez.xcan.core.ui.components.ModuleHeader
import com.pavloglez.xcan.core.ui.components.OscilloscopeTrace
import com.pavloglez.xcan.core.ui.components.StatusPill
import com.pavloglez.xcan.core.ui.components.TactileKey
import com.pavloglez.xcan.core.ui.components.TactileKeyVariant
import com.pavloglez.xcan.core.ui.components.bounceClick
import com.pavloglez.xcan.core.ui.theme.Amber
import com.pavloglez.xcan.core.ui.theme.Chalk
import com.pavloglez.xcan.core.ui.theme.ChassisHigh
import com.pavloglez.xcan.core.ui.theme.ChassisLowest
import com.pavloglez.xcan.core.ui.theme.ChassisSurface
import com.pavloglez.xcan.core.ui.theme.GridGray
import com.pavloglez.xcan.core.ui.theme.RacingGreen
import com.pavloglez.xcan.core.ui.theme.SubGridText
import com.pavloglez.xcan.core.ui.theme.TelemetryType
import com.pavloglez.xcan.core.ui.theme.Vermilion
import com.pavloglez.xcan.core.ui.theme.XCanTokens
import com.pavloglez.xcan.feature.logging.presentation.LogDetailEffect
import com.pavloglez.xcan.feature.logging.presentation.LogSessionDetailState
import com.pavloglez.xcan.feature.logging.presentation.LogSessionDetailViewModel
import com.pavloglez.xcan.feature.logging.presentation.SensorMetricSeries
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LogSessionDetailRoute(
    sessionId: String,
    viewModel: LogSessionDetailViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var bannerMessage by remember { mutableStateOf<String?>(null) }

    val csvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            context.contentResolver.openOutputStream(uri)?.let { stream ->
                viewModel.exportCsvToStream(stream)
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.effect.collect { effect ->
            when (effect) {
                is LogDetailEffect.LaunchCsvExport -> csvLauncher.launch(effect.suggestedFileName)
                is LogDetailEffect.ShowMessage -> bannerMessage = effect.message
            }
        }
    }

    LaunchedEffect(bannerMessage) {
        if (bannerMessage != null) {
            delay(3200L)
            bannerMessage = null
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LogSessionDetailScreen(
            state = state,
            onExportCsv = { viewModel.requestCsvExport() }
        )

        HwToastBanner(
            visible = bannerMessage != null,
            message = bannerMessage.orEmpty(),
            onDismiss = { bannerMessage = null },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = XCanTokens.ScreenMargin, vertical = 12.dp)
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LogSessionDetailScreen(
    state: LogSessionDetailState,
    modifier: Modifier = Modifier,
    onExportCsv: () -> Unit = {}
) {
    var scrubFraction by rememberSaveable { mutableFloatStateOf(1f) }
    var isPlaying by rememberSaveable { mutableStateOf(false) }
    var playbackRate by rememberSaveable { mutableFloatStateOf(1f) }
    var isLooping by rememberSaveable { mutableStateOf(true) }
    var selectedPidFilter by rememberSaveable { mutableStateOf("ALL") }

    val durationSec = state.durationSec.coerceAtLeast(1f)

    LaunchedEffect(isPlaying, playbackRate, isLooping, durationSec) {
        if (!isPlaying) return@LaunchedEffect
        if (scrubFraction >= 0.999f) scrubFraction = 0f
        while (isPlaying) {
            delay(50L)
            val delta = (0.05f * playbackRate) / durationSec.coerceAtLeast(2f)
            val next = scrubFraction + delta
            if (next >= 1f) {
                if (isLooping) {
                    scrubFraction = 0f
                } else {
                    scrubFraction = 1f
                    isPlaying = false
                }
            } else {
                scrubFraction = next
            }
        }
    }

    val visibleSeries = remember(state.series, selectedPidFilter) {
        if (selectedPidFilter == "ALL") {
            state.series
        } else {
            state.series.filter { it.pid == selectedPidFilter }
        }
    }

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
            // 1. SESSION METADATA HARDWARE HEADER
            item(key = "session_meta") {
                val dateFmt = remember { SimpleDateFormat("MMM dd, yyyy · HH:mm:ss", Locale.US) }
                val startStr = state.session?.startTimeMs?.let { dateFmt.format(Date(it)).uppercase() } ?: "TIMESTAMP UNKNOWN"
                ChassisPanel(showCrosshairs = true, modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ModuleHeader(
                            indexTag = "[LOG]",
                            title = state.session?.carLabel ?: "SESSION TELEMETRY",
                            trailingText = String.format(Locale.US, "%.1fHZ", state.effectiveHz)
                        )
                        Text(
                            text = "SESSION #${state.session?.id?.take(6)?.uppercase() ?: "000"} · $startStr",
                            style = TelemetryType.LabelSm,
                            color = SubGridText
                        )
                        Text(
                            text = String.format(
                                Locale.US,
                                "[%.1f SEC · %d SAMPLES CAPTURED]",
                                state.durationSec,
                                state.totalSamples
                            ),
                            style = TelemetryType.LabelMd,
                            color = Chalk
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TactileKey(
                                label = "[CSV DUMP]",
                                icon = Icons.Filled.Download,
                                variant = TactileKeyVariant.VERMILION,
                                enabled = state.series.isNotEmpty(),
                                testTag = "btn_export_csv",
                                onClick = onExportCsv,
                                modifier = Modifier.weight(1f)
                            )
                            TactileKey(
                                label = if (isPlaying) "[PLAYING]" else "[PLAYBACK READY]",
                                icon = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                isActive = isPlaying,
                                enabled = state.series.isNotEmpty(),
                                onClick = { isPlaying = !isPlaying },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            if (!state.isLoading && state.series.isEmpty()) {
                item(key = "empty_session") {
                    ChassisPanel(inverted = true, modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            ModuleHeader(indexTag = "[EMPTY]", title = "NO SAMPLES CAPTURED", inverted = true)
                            Text(
                                text = "No data recorded in this session",
                                style = TelemetryType.BodyMd,
                                color = ChassisLowest
                            )
                        }
                    }
                }
            } else {
                // 2. PINNED STICKY TELEMETRY SCRUBHEAD & INSPECTOR
                stickyHeader(key = "scrubber") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(ChassisSurface)
                    ) {
                        ChassisPanel(modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = String.format(Locale.US, "▶ INDEX T+%05.2fs", scrubFraction * state.durationSec),
                                        style = TelemetryType.LabelMd,
                                        color = Vermilion
                                    )
                                    Text(
                                        text = String.format(Locale.US, "RATE: %.1fX · DRAG TRACE TO SCRUB", playbackRate),
                                        style = TelemetryType.LabelSm,
                                        color = SubGridText
                                    )
                                }
                                Slider(
                                    value = scrubFraction,
                                    onValueChange = {
                                        isPlaying = false
                                        scrubFraction = it
                                    },
                                    colors = SliderDefaults.colors(
                                        thumbColor = Vermilion,
                                        activeTrackColor = Vermilion,
                                        inactiveTrackColor = GridGray
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            ChassisLowest.copy(alpha = 0.7f),
                                            Color.Transparent
                                        )
                                    )
                                )
                        )
                    }
                }

                // 3. SENSOR WAVEFORM ARTICLES (WITH DIRECT 1:1 WAVEFORM SCRUBBING)
                items(visibleSeries, key = { it.pid }) { series ->
                    SensorWaveformArticle(
                        series = series,
                        scrubFraction = scrubFraction,
                        onScrubChange = { nextFraction ->
                            isPlaying = false
                            scrubFraction = nextFraction
                        }
                    )
                }

                // 4. OP-1 MODULAR HARDWARE PLAYBACK CONSOLE
                item(key = "playback_console") {
                    ChassisPanel(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            ModuleHeader(
                                indexTag = "[CH SELECTOR]",
                                title = "CHANNEL FILTER",
                                trailingText = "FIFO OK",
                                trailingColor = RacingGreen
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ChannelChip(
                                    label = "ALL",
                                    selected = selectedPidFilter == "ALL",
                                    onClick = { selectedPidFilter = "ALL" }
                                )
                                state.series.forEach { s ->
                                    ChannelChip(
                                        label = s.pid,
                                        selected = selectedPidFilter == s.pid,
                                        onClick = { selectedPidFilter = s.pid }
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                TactileKey(
                                    label = "0.5X",
                                    indexTag = "[RW]",
                                    icon = Icons.Filled.FastRewind,
                                    compact = true,
                                    isActive = playbackRate == 0.5f,
                                    onClick = { playbackRate = 0.5f },
                                    modifier = Modifier.weight(1f)
                                )
                                TactileKey(
                                    label = if (isPlaying) "PAUSE" else "PLAY",
                                    indexTag = "[RUN]",
                                    icon = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    variant = TactileKeyVariant.VERMILION,
                                    compact = true,
                                    testTag = "btn_playback_toggle",
                                    onClick = { isPlaying = !isPlaying },
                                    modifier = Modifier.weight(1.2f)
                                )
                                TactileKey(
                                    label = "2.0X",
                                    indexTag = "[FF]",
                                    icon = Icons.Filled.FastForward,
                                    compact = true,
                                    isActive = playbackRate == 2.0f,
                                    onClick = { playbackRate = if (playbackRate == 2.0f) 1.0f else 2.0f },
                                    modifier = Modifier.weight(1f)
                                )
                                TactileKey(
                                    label = if (isLooping) "ON" else "OFF",
                                    indexTag = "[LP]",
                                    icon = Icons.Filled.Repeat,
                                    compact = true,
                                    isActive = isLooping,
                                    onClick = { isLooping = !isLooping },
                                    modifier = Modifier.weight(0.9f)
                                )
                            }
                        }
                    }
                }
            }
            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun SensorWaveformArticle(
    series: SensorMetricSeries,
    scrubFraction: Float,
    onScrubChange: (Float) -> Unit
) {
    val values = remember(series.entries) { series.entries.map { it.value } }
    val cursorIdx = if (values.isEmpty()) 0 else ((values.size - 1) * scrubFraction).toInt().coerceIn(0, values.lastIndex)
    val cursorVal = values.getOrNull(cursorIdx)

    ChassisPanel(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPill(label = series.pid, accentColor = Vermilion, textColor = Vermilion)
                        StatusPill(label = "${series.entries.size} pts")
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = series.displayName,
                        style = TelemetryType.HeadlineMd,
                        color = Chalk
                    )
                }
                GhostReadout(
                    valueText = cursorVal?.let { String.format(Locale.US, "%.1f", it) } ?: "--.-",
                    unitText = series.unit,
                    ghostPattern = "8888.8",
                    valueStyle = TelemetryType.HeadlineLg,
                    valueColor = Vermilion
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(XCanTokens.CornerMicro))
                    .background(ChassisLowest)
                    .border(XCanTokens.BorderHairline, GridGray, RoundedCornerShape(XCanTokens.CornerMicro))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                StatCell("MIN", String.format(Locale.US, "%.1f %s", series.minValue, series.unit))
                StatCell("AVG", String.format(Locale.US, "%.1f %s", series.avgValue, series.unit))
                StatCell("MAX", String.format(Locale.US, "%.1f %s", series.maxValue, series.unit), accent = Amber)
            }

            OscilloscopeTrace(
                samples = values,
                scrubFraction = scrubFraction,
                onScrubChange = onScrubChange,
                height = 116.dp,
                topLeftOverlay = "+ ${String.format(Locale.US, "%.1f", series.maxValue)}",
                bottomRightOverlay = "[CAL ${series.pid}]",
                semanticsDescription = "${series.displayName} waveform",
                testTag = "trace_${series.pid}"
            )
        }
    }
}

@Composable
private fun StatCell(
    label: String,
    value: String,
    accent: Color = Chalk
) {
    Column {
        Text(label, style = TelemetryType.LabelSm, color = SubGridText)
        Text(value, style = TelemetryType.LabelMd, color = accent)
    }
}

@Composable
private fun ChannelChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .bounceClick(
                role = Role.Tab,
                onClick = onClick
            )
            .clip(RoundedCornerShape(XCanTokens.CornerMicro))
            .background(if (selected) Vermilion else ChassisHigh)
            .border(XCanTokens.BorderHairline, if (selected) Vermilion else GridGray, RoundedCornerShape(XCanTokens.CornerMicro))
            .padding(horizontal = 12.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = TelemetryType.LabelMd,
            color = if (selected) ChassisLowest else Chalk
        )
    }
}
