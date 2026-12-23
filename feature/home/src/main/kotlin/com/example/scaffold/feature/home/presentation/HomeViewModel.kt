package com.example.scaffold.feature.home.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.scaffold.feature.home.data.HomeRepository
import com.example.scaffold.feature.home.domain.HomeItem
import com.example.scaffold.result.AppResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class HomeUiState(
    val loading: Boolean = true,
    val items: List<HomeItem> = emptyList(),
    val errorMessage: String? = null,
)

class HomeViewModel(private val repository: HomeRepository) : ViewModel() {
    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    init { reload() }

    /** 页面重试复用同一入口，避免多个分支产生不一致的加载状态。 */
    fun reload() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(loading = true, errorMessage = null)
            when (val result = repository.load()) {
                is AppResult.Success -> _uiState.value = HomeUiState(loading = false, items = result.value)
                is AppResult.Failure -> _uiState.value = HomeUiState(loading = false, errorMessage = result.message)
            }
        }
    }
}
