package com.pavloglez.xcan.feature.config.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pavloglez.xcan.core.bluetooth.BleDataSource
import com.pavloglez.xcan.core.data.UserPreferencesRepository
import com.pavloglez.xcan.core.model.AdapterCapabilities
import com.pavloglez.xcan.core.model.LinkMetrics
import com.pavloglez.xcan.core.model.ObdConstants
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ConfigState(
    val useMetric: Boolean = false,
    val overrideProtocol: String = DEFAULT_OBD_PROTOCOL,
    val adapterCapabilities: AdapterCapabilities? = null,
    val linkMetrics: LinkMetrics = LinkMetrics()
)

sealed interface ConfigIntent {
    data class ToggleMetric(val metric: Boolean) : ConfigIntent
    data class SetProtocol(val protocol: String) : ConfigIntent
}

private const val DEFAULT_OBD_PROTOCOL = "AUTO"

@HiltViewModel
class ConfigViewModel @Inject constructor(
    private val userPreferencesRepository: UserPreferencesRepository,
    private val bleDataSource: BleDataSource?
) : ViewModel() {

    constructor(userPreferencesRepository: UserPreferencesRepository) : this(
        userPreferencesRepository = userPreferencesRepository,
        bleDataSource = null
    )

    private val protocolFlow: Flow<String> = runCatching { userPreferencesRepository.preferredProtocol }
        .getOrElse { flowOf(DEFAULT_OBD_PROTOCOL) }
        .onStart { emit(DEFAULT_OBD_PROTOCOL) }
        .distinctUntilChanged()

    private val capsFlow: Flow<AdapterCapabilities?> = runCatching { bleDataSource?.adapterCapabilities }
        .getOrNull()
        ?.onStart { emit(null) }
        ?.distinctUntilChanged()
        ?: flowOf(null)

    private val metricsFlow: Flow<LinkMetrics> = runCatching { bleDataSource?.linkMetrics }
        .getOrNull()
        ?.onStart { emit(LinkMetrics()) }
        ?.distinctUntilChanged()
        ?: flowOf(LinkMetrics())

    val state: StateFlow<ConfigState> = combine(
        userPreferencesRepository.useMetric,
        protocolFlow,
        capsFlow,
        metricsFlow
    ) { useMetric, proto, caps, metrics ->
        ConfigState(
            useMetric = useMetric,
            overrideProtocol = proto,
            adapterCapabilities = caps,
            linkMetrics = metrics
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(ObdConstants.STOP_TIMEOUT_MS),
        initialValue = ConfigState()
    )

    fun onIntent(intent: ConfigIntent) {
        when (intent) {
            is ConfigIntent.ToggleMetric -> {
                viewModelScope.launch {
                    userPreferencesRepository.setUseMetric(intent.metric)
                }
            }
            is ConfigIntent.SetProtocol -> {
                viewModelScope.launch {
                    userPreferencesRepository.setPreferredProtocol(intent.protocol)
                    bleDataSource?.applyPreferredProtocol(intent.protocol)
                }
            }
        }
    }
}
