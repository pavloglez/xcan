package com.pavloglez.xcan.feature.diagnostics

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import com.pavloglez.xcan.core.bluetooth.ConnectionStatus
import com.pavloglez.xcan.core.model.DiagnosticTroubleCode
import com.pavloglez.xcan.core.model.FreezeFrameSnapshot
import com.pavloglez.xcan.core.ui.theme.XCanTheme
import com.pavloglez.xcan.feature.diagnostics.presentation.DiagnosticsState
import com.pavloglez.xcan.feature.diagnostics.presentation.ScanStatus
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w1000dp-h1800dp")
class DiagnosticsScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `shows connect message when disconnected`() {
        composeTestRule.setContent {
            XCanTheme {
                DiagnosticsScreen(
                    state = DiagnosticsState(connectionStatus = ConnectionStatus.DISCONNECTED),
                    onScanClicked = {},
                    onClearClicked = {}
                )
            }
        }

        composeTestRule.onNodeWithText("Please connect to the OBD2 adapter to run a scan.").assertIsDisplayed()
    }

    @Test
    fun `shows scan key when connected and triggers scan`() {
        var clicked = false
        composeTestRule.setContent {
            XCanTheme {
                DiagnosticsScreen(
                    state = DiagnosticsState(connectionStatus = ConnectionStatus.CONNECTED),
                    onScanClicked = { clicked = true },
                    onClearClicked = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("btn_scan_dtcs").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_scan_dtcs").performClick()
        assertTrue(clicked)
    }

    @Test
    fun `shows Stitch scanning progress console and abort key when scanning`() {
        var aborted = false
        composeTestRule.setContent {
            XCanTheme {
                DiagnosticsScreen(
                    state = DiagnosticsState(
                        connectionStatus = ConnectionStatus.CONNECTED,
                        scanStatus = ScanStatus.SCANNING
                    ),
                    onScanClicked = {},
                    onClearClicked = {},
                    onAbortScan = { aborted = true }
                )
            }
        }

        composeTestRule.onNodeWithText("BUS INTERROGATION").assertIsDisplayed()
        composeTestRule.onNodeWithText("MODULE MATRIX").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_abort_scan").performClick()
        assertTrue(aborted)
    }

    @Test
    fun `shows healthy message when no faults`() {
        composeTestRule.setContent {
            XCanTheme {
                DiagnosticsScreen(
                    state = DiagnosticsState(
                        connectionStatus = ConnectionStatus.CONNECTED,
                        scanStatus = ScanStatus.SUCCESS,
                        faultCodes = emptyList()
                    ),
                    onScanClicked = {},
                    onClearClicked = {}
                )
            }
        }

        composeTestRule.onNodeWithText("No fault codes detected. Your vehicle is healthy!").assertIsDisplayed()
    }

    @Test
    fun `shows fault codes and freeze frame snapshot when success`() {
        val code = DiagnosticTroubleCode("P0300", "Random/Multiple Cylinder Misfire Detected")
        composeTestRule.setContent {
            XCanTheme {
                DiagnosticsScreen(
                    state = DiagnosticsState(
                        connectionStatus = ConnectionStatus.CONNECTED,
                        scanStatus = ScanStatus.SUCCESS,
                        faultCodes = listOf(code),
                        freezeFrame = FreezeFrameSnapshot(
                            triggerDtc = "P0300",
                            rpm = 2140f,
                            speedKmh = 58f,
                            coolantCelsius = 88f
                        )
                    ),
                    onScanClicked = {},
                    onClearClicked = {}
                )
            }
        }

        composeTestRule.onNodeWithText("P0300").assertIsDisplayed()
        composeTestRule.onNodeWithText("Random/Multiple Cylinder Misfire Detected").assertIsDisplayed()
        composeTestRule.onNodeWithText("STORED").assertIsDisplayed()
        composeTestRule.onNodeWithText("[ POWERTRAIN · GENERAL ]").assertIsDisplayed()
        composeTestRule.onNodeWithText("2140").assertIsDisplayed()
    }

    @Test
    fun `hold to clear ignores short tap and commits after full 1200ms hold`() {
        var cleared = false
        val code = DiagnosticTroubleCode("P0171", "System Too Lean")
        composeTestRule.setContent {
            XCanTheme {
                DiagnosticsScreen(
                    state = DiagnosticsState(
                        connectionStatus = ConnectionStatus.CONNECTED,
                        scanStatus = ScanStatus.SUCCESS,
                        faultCodes = listOf(code)
                    ),
                    onScanClicked = {},
                    onClearClicked = { cleared = true }
                )
            }
        }

        composeTestRule.onNodeWithTag("btn_clear_dtcs").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("CONFIRM ECU DTC ERASE").assertIsDisplayed()

        // Short tap (< 1200ms) must NOT erase ECU fault codes
        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.onNodeWithTag("btn_confirm_clear_dtcs").performTouchInput { down(center) }
        composeTestRule.mainClock.advanceTimeBy(250L)
        assertFalse(cleared)
        composeTestRule.onNodeWithTag("btn_confirm_clear_dtcs").performTouchInput { up() }
        composeTestRule.mainClock.advanceTimeBy(400L)
        assertFalse(cleared)

        // Deliberate 1.2s+ hold commits Mode 04 erase and auto-closes confirmation plate
        composeTestRule.onNodeWithTag("btn_confirm_clear_dtcs").performTouchInput { down(center) }
        composeTestRule.mainClock.advanceTimeBy(1_350L)
        assertTrue(cleared)
        composeTestRule.onRoot().performTouchInput { up() }
        composeTestRule.mainClock.autoAdvance = true
        composeTestRule.waitForIdle()
    }
}
