package com.vm.fileexplorer.feature.tools

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.vm.fileexplorer.core.common.AppResult
import com.vm.fileexplorer.core.common.UiState
import com.vm.fileexplorer.data.filesystem.DuplicateGroup
import com.vm.fileexplorer.data.local.InstantListCache
import com.vm.fileexplorer.data.repository.FileRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

data class DuplicatesUiState(
    val scanState: UiState<List<DuplicateGroup>> = UiState.Loading,
    val selectedPaths: Set<String> = emptySet(),
    val statusMessage: String? = null,
    val isRefreshing: Boolean = false
)

class DuplicatesViewModel(
    private val fileRepository: FileRepository
) : ViewModel() {

    private var scanJob: Job? = null
    private val _uiState = MutableStateFlow(DuplicatesUiState())
    val uiState: StateFlow<DuplicatesUiState> = _uiState.asStateFlow()

    init {
        scan()
    }

    fun scan(pullRefresh: Boolean = false) {
        scanJob?.cancel()
        scanJob = viewModelScope.launch {
            val cachedDups = InstantListCache.cachedDuplicates
            _uiState.update {
                when {
                    pullRefresh -> it.copy(isRefreshing = true, selectedPaths = emptySet())
                    !cachedDups.isNullOrEmpty() -> it.copy(scanState = UiState.Success(cachedDups), selectedPaths = emptySet())
                    else -> it.copy(scanState = UiState.Loading, selectedPaths = emptySet())
                }
            }
            var finalState: UiState<List<DuplicateGroup>> = UiState.Empty
            fileRepository.findDuplicatesStream(fileRepository.getPrimaryRootPath()).collect { res ->
                when (res) {
                    is AppResult.Success -> {
                        if (res.data.isNotEmpty()) {
                            InstantListCache.cachedDuplicates = res.data
                            finalState = UiState.Success(res.data)
                            _uiState.update {
                                it.copy(scanState = UiState.Success(res.data))
                            }
                        } else {
                            finalState = UiState.Empty
                        }
                    }
                    is AppResult.Failure -> {
                        finalState = UiState.Error(res.reason, res.detail)
                    }
                }
            }
            _uiState.update { it.copy(isRefreshing = false, scanState = finalState) }
        }
    }

    fun toggleSelect(path: String) {
        _uiState.update { state ->
            val next = state.selectedPaths.toMutableSet()
            if (!next.add(path)) next.remove(path)
            state.copy(selectedPaths = next)
        }
    }

    fun selectAllCopiesKeepFirst() {
        val groups = (_uiState.value.scanState as? UiState.Success)?.data ?: return
        val copies = groups.flatMap { group -> group.files.drop(1).map { it.path } }.toSet()
        _uiState.update { it.copy(selectedPaths = copies) }
    }

    fun clearSelection() {
        _uiState.update { it.copy(selectedPaths = emptySet()) }
    }

    fun trashSelected(onDone: (Int) -> Unit, onError: (String) -> Unit = {}) {
        val paths = _uiState.value.selectedPaths.toList()
        if (paths.isEmpty()) return
        viewModelScope.launch {
            when (val res = fileRepository.moveToTrash(paths)) {
                is AppResult.Success -> {
                    onDone(res.data)
                    scan()
                }
                is AppResult.Failure -> onError(res.detail ?: res.reason.name)
            }
        }
    }

    companion object {
        fun factory(fileRepository: FileRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return DuplicatesViewModel(fileRepository) as T
                }
            }
    }
}
