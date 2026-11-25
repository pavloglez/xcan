package com.pavloglez.xcan.feature.canbus

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import com.pavloglez.xcan.core.bluetooth.ConnectionStatus
import com.pavloglez.xcan.core.model.CanBusProfile
import com.pavloglez.xcan.core.model.EcuNode
import com.pavloglez.xcan.core.model.GatewayStatus
import com.pavloglez.xcan.core.ui.theme.XCanTheme
import com.pavloglez.xcan.feature.canbus.presentation.CanBusTab
import com.pavloglez.xcan.feature.canbus.presentation.CanBusUiState
import com.pavloglez.xcan.feature.canbus.presentation.DiscoveryStatus
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class CanBusScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `ECU Map renders discovered ECU VIN and error states`() {
        val ecu = EcuNode(
            requestId = 0x7E0,
            responseId = 0x7E8,
            isExtended = false,
            busProfile = CanBusProfile.HS_CAN_11_500,
            name = "Engine Control Module (ECM)",
            vin = "1HGCM82633A004352",
            dtcCount = 2
        )
        composeTestRule.setContent {
            XCanTheme {
                CanBusScreen(
                    state = CanBusUiState(
                        selectedTab = CanBusTab.ECU_MAP,
                        connectionStatus = ConnectionStatus.CONNECTED,
                        discoveryStatus = DiscoveryStatus.Error("Adapter rejected STP51"),
                        discoveredEcus = listOf(ecu)
                    ),
                    onIntent = {},
                    onBackClick = {}
                )
            }
        }

        composeTestRule.onNodeWithText("Adapter rejected STP51").assertIsDisplayed()
        composeTestRule.onNodeWithText("Engine Control Module (ECM)").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("VIN: 1HGCM82633A004352").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("2 DTCs").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `Monitor tab displays Filtered Diagnostic Gateway banner with UDS switch CTA`() {
        composeTestRule.setContent {
            XCanTheme {
                CanBusScreen(
                    state = CanBusUiState(
                        selectedTab = CanBusTab.MONITOR,
                        connectionStatus = ConnectionStatus.CONNECTED,
                        gatewayStatus = GatewayStatus.FILTERED_GATEWAY,
                        monitorBannerMessage = "Filtered Diagnostic Gateway detected."
                    ),
                    onIntent = {},
                    onBackClick = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("monitor_warning_banner").assertIsDisplayed()
        composeTestRule.onNodeWithText("Switch to Active UDS DID Poll").assertIsDisplayed()
    }

    @Test
    fun `TX Console shows disarmed status and safety warning`() {
        composeTestRule.setContent {
            XCanTheme {
                CanBusScreen(
                    state = CanBusUiState(
                        selectedTab = CanBusTab.TX_CONSOLE,
                        connectionStatus = ConnectionStatus.CONNECTED,
                        isArmed = false,
                        lastVerifiedSpeedKph = 0f
                    ),
                    onIntent = {},
                    onBackClick = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("tx_arm_status").assertIsDisplayed()
        composeTestRule.onNodeWithText("TX DISARMED (Safe)").assertIsDisplayed()
        composeTestRule.onNodeWithText("Speed interlock: 0 km/h (Standstill OK)").assertIsDisplayed()
    }
}
