package com.pavloglez.xcan.feature.dashboard

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.pavloglez.xcan.core.bluetooth.ConnectionStatus
import com.pavloglez.xcan.core.model.ObdSensor
import com.pavloglez.xcan.core.model.TelemetryFrame
import com.pavloglez.xcan.core.model.TrackSessionState
import com.pavloglez.xcan.core.ui.theme.Vermilion
import com.pavloglez.xcan.core.ui.theme.XCanTheme
import com.pavloglez.xcan.feature.dashboard.presentation.DashboardUIState
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w1000dp-h1800dp")
class DashboardScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun showsConnectOBDIIButtonWhenDisconnectedAndRendersGhostPlaceholders() {
        var connectClicked = false
        composeTestRule.setContent {
            XCanTheme {
                DashboardScreen(
                    state = DashboardUIState(connectionStatus = ConnectionStatus.DISCONNECTED),
                    onConnect = { connectClicked = true },
                    onDisconnect = {},
                    onShowCarSelect = {},
                    onShowLogs = {},
                    onShowConfig = {},
                    onStartLog = {},
                    onPauseLog = {},
                    onResumeLog = {},
                    onStopLog = {},
                    onToggleTrackMode = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("btn_connect_obd").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_connect_obd").performClick()
        assertTrue(connectClicked)
        composeTestRule.onNodeWithText("[OBD-II LINK: STANDBY / OFFLINE]").assertIsDisplayed()
    }

    @Test
    fun showsConnectingButtonWhenConnecting() {
        composeTestRule.setContent {
            XCanTheme {
                DashboardScreen(
                    state = DashboardUIState(connectionStatus = ConnectionStatus.CONNECTING),
                    onConnect = {},
                    onDisconnect = {},
                    onShowCarSelect = {},
                    onShowLogs = {},
                    onShowConfig = {},
                    onStartLog = {},
                    onPauseLog = {},
                    onResumeLog = {},
                    onStopLog = {},
                    onToggleTrackMode = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("btn_connecting_obd").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_connecting_obd").assertIsNotEnabled()
    }

    @Test
    fun showsDisconnectAndBentoReadoutsWhenConnected() {
        var disconnectClicked = false
        val telemetryFrame = TelemetryFrame(
            id = "id",
            timestampMs = 1_000L,
            sensors = mapOf("010C" to 2480f, "010D" to 74f, "0104" to 42f, "0105" to 89f)
        )

        composeTestRule.setContent {
            XCanTheme {
                DashboardScreen(
                    state = DashboardUIState(
                        connectionStatus = ConnectionStatus.CONNECTED,
                        telemetry = telemetryFrame,
                        useMetric = true,
                        estimatedGear = "4",
                        selectedSensors = setOf("010C", "010D"),
                        allKnownSensors = listOf(
                            ObdSensor(pid = "010C", displayName = "RPM", unit = "rpm", expectedBytes = 2, formula = ""),
                            ObdSensor(pid = "010D", displayName = "Speed", unit = "km/h", expectedBytes = 1, formula = "")
                        )
                    ),
                    onConnect = {},
                    onDisconnect = { disconnectClicked = true },
                    onShowCarSelect = {},
                    onShowLogs = {},
                    onShowConfig = {},
                    onStartLog = {},
                    onPauseLog = {},
                    onResumeLog = {},
                    onStopLog = {},
                    onToggleTrackMode = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("btn_disconnect_obd").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_disconnect_obd").performClick()
        assertTrue(disconnectClicked)

        composeTestRule.onNodeWithText("2480").assertIsDisplayed()
        composeTestRule.onNodeWithText("74").assertIsDisplayed()
        composeTestRule.onNodeWithText("[GEAR: 4]").assertIsDisplayed()
    }

    @Test
    fun trackModeRendersLapControlsAndVitals() {
        var lapMarked = false
        var pitClicked = false
        composeTestRule.setContent {
            XCanTheme {
                DashboardScreen(
                    state = DashboardUIState(
                        connectionStatus = ConnectionStatus.CONNECTED,
                        isTrackMode = true,
                        useMetric = false,
                        estimatedGear = "4",
                        telemetry = TelemetryFrame(
                            id = "track",
                            timestampMs = 2_000L,
                            sensors = mapOf("010C" to 5420f, "010D" to 190f, "015C" to 104f, "0111" to 88f)
                        ),
                        trackSession = TrackSessionState(
                            isActive = true,
                            currentLapNumber = 4,
                            lastLapDeltaMs = -340L
                        )
                    ),
                    onConnect = {},
                    onDisconnect = {},
                    onShowCarSelect = {},
                    onShowLogs = {},
                    onShowConfig = {},
                    onStartLog = {},
                    onPauseLog = {},
                    onResumeLog = {},
                    onStopLog = {},
                    onToggleTrackMode = {},
                    onMarkLap = { lapMarked = true },
                    onPitIn = { pitClicked = true }
                )
            }
        }

        composeTestRule.onNodeWithText("TRACK MODE").assertIsDisplayed()
        composeTestRule.onNodeWithText("LAP 04").assertIsDisplayed()
        composeTestRule.onNodeWithText("-0.34s").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_mark_lap").performClick()
        assertTrue(lapMarked)
        composeTestRule.onNodeWithTag("btn_exit_track_top").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_exit_track_top").performClick()
        assertTrue(pitClicked)
    }

    @Test
    fun telemetryDial_displaysTitleValueAndLabelAcrossRotations() {
        var currentAngle by mutableFloatStateOf(0f)
        composeTestRule.setContent {
            XCanTheme {
                TelemetryDial(
                    title = "Engine RPM",
                    value = 4200f,
                    maxValue = 8000f,
                    label = "RPM",
                    color = Vermilion,
                    rotationAngle = currentAngle
                )
            }
        }

        val testAngles = listOf(0f, -90f, 90f, 180f)
        for (angle in testAngles) {
            currentAngle = angle
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithText("Engine RPM").assertIsDisplayed()
            composeTestRule.onNodeWithText("4200").assertIsDisplayed()
            composeTestRule.onNodeWithText("RPM").assertIsDisplayed()
        }
    }
}
