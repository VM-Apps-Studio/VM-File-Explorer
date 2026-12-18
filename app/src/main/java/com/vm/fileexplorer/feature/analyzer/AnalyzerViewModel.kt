package com.vm.fileexplorer.feature.analyzer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.vm.fileexplorer.core.common.AppResult
import com.vm.fileexplorer.core.common.UiState
import com.vm.fileexplorer.data.filesystem.StorageBreakdown
import com.vm.fileexplorer.data.local.InstantListCache
import com.vm.fileexplorer.data.repository.FileRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class AnalyzerViewModel(
    private val fileRepository: FileRepository
) : ViewModel() {

    private var analyzeJob: Job? = null
    private val _uiState = MutableStateFlow<UiState<StorageBreakdown>>(UiState.Loading)
    val uiState: StateFlow<UiState<StorageBreakdown>> = _uiState.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    init {
        analyze()
    }

    fun analyze(pullRefresh: Boolean = false) {
        analyzeJob?.cancel()
        analyzeJob = viewModelScope.launch {
            val cached = InstantListCache.cachedStorageBreakdown
            if (pullRefresh) {
                _isRefreshing.value = true
            } else if (cached != null) {
                _uiState.value = UiState.Success(cached)
            } else {
                _uiState.value = UiState.Loading
            }
            val root = fileRepository.getPrimaryRootPath()
            fileRepository.analyzeStorageStream(root).collect { res ->
                _uiState.value = when (res) {
                    is AppResult.Success -> {
                        InstantListCache.cachedStorageBreakdown = res.data
                        UiState.Success(res.data)
                    }
                    is AppResult.Failure -> UiState.Error(res.reason, res.detail)
                }
            }
            _isRefreshing.value = false
        }
    }

    companion object {
        fun factory(fileRepository: FileRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return AnalyzerViewModel(fileRepository) as T
                }
            }
    }
}
