package com.pavloglez.xcan

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.pavloglez.xcan.core.bluetooth.BleDataSource
import com.pavloglez.xcan.core.bluetooth.ConnectionStatus
import com.pavloglez.xcan.core.data.CarRepository
import com.pavloglez.xcan.core.data.LoggingService
import com.pavloglez.xcan.core.data.LoggingState
import com.pavloglez.xcan.core.model.CarProfile
import com.pavloglez.xcan.core.ui.components.LocalActiveCarName
import com.pavloglez.xcan.core.ui.theme.XCanTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var carRepository: CarRepository

    @Inject
    lateinit var bleDataSource: BleDataSource

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            XCanTheme {
                val activeCar by carRepository.getActiveCar().collectAsStateWithLifecycle(initialValue = null)
                val allCars by carRepository.getAllCars().collectAsStateWithLifecycle(initialValue = emptyList())
                val connectionStatus by bleDataSource.connectionState.collectAsStateWithLifecycle(
                    initialValue = ConnectionStatus.DISCONNECTED
                )
                val isVirtualSession by bleDataSource.isVirtualSession.collectAsStateWithLifecycle()
                val linkMetrics by bleDataSource.linkMetrics.collectAsStateWithLifecycle(
                    initialValue = com.pavloglez.xcan.core.model.LinkMetrics()
                )
                val loggingState by LoggingService.loggingState.collectAsStateWithLifecycle()

                CompositionLocalProvider(
                    LocalActiveCarName provides activeCar?.name
                ) {
                    XCanAppShell(
                        activeCar = activeCar,
                        allCars = allCars,
                        isConnected = connectionStatus == ConnectionStatus.CONNECTED,
                        isRecording = loggingState is LoggingState.Recording,
                        isVirtualSession = isVirtualSession,
                        linkMetrics = linkMetrics,
                        onSelectCar = { carId ->
                            lifecycleScope.launch { carRepository.setActiveCar(carId) }
                        },
                        onAddCar = { make, model, year ->
                            lifecycleScope.launch {
                                val id = UUID.randomUUID().toString()
                                carRepository.addCar(
                                    CarProfile(
                                        id = id,
                                        name = "$year $make $model",
                                        make = make,
                                        model = model,
                                        year = year,
                                        isActive = true
                                    )
                                )
                                carRepository.setActiveCar(id)
                            }
                        }
                    )
                }
            }
        }
    }
}
