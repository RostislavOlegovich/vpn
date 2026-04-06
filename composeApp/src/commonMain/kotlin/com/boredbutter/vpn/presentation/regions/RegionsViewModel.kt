package com.boredbutter.vpn.presentation.regions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.boredbutter.vpn.data.local.settings.AppSettingsLocalDataSource
import com.boredbutter.vpn.domain.VpnRegion
import com.boredbutter.vpn.domain.VpnRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RegionsUiState(
    val regions: List<VpnRegion> = emptyList(),
    val selectedRegionId: String = "",
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
)

class RegionsViewModel(
    private val repository: VpnRepository,
    private val settingsLocalDataSource: AppSettingsLocalDataSource,
) : ViewModel() {
    private val _state = MutableStateFlow(RegionsUiState())
    val state: StateFlow<RegionsUiState> = _state.asStateFlow()

    init {
        observeSettings()
        refresh()
    }

    fun refresh() {
        _state.update { current ->
            current.copy(isLoading = true, errorMessage = null)
        }
        viewModelScope.launch {
            runCatching {
                val settings = settingsLocalDataSource.getSettings()
                repository.loadRegions(settings)
            }.onSuccess { regions ->
                _state.update { current ->
                    current.copy(
                        regions = regions,
                        isLoading = false,
                    )
                }
            }.onFailure { error ->
                _state.update { current ->
                    current.copy(
                        isLoading = false,
                        errorMessage = error.message ?: "Unable to load regions.",
                    )
                }
            }
        }
    }

    fun selectRegion(regionId: String) {
        viewModelScope.launch {
            settingsLocalDataSource.update { current ->
                current.copy(preferredRegionId = regionId)
            }
        }
    }

    private fun observeSettings() {
        viewModelScope.launch {
            settingsLocalDataSource.settingsFlow.collectLatest { settings ->
                _state.update { current ->
                    current.copy(selectedRegionId = settings.preferredRegionId)
                }
            }
        }
    }
}
