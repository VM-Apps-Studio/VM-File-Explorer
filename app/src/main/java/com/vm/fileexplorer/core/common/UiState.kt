package com.vm.fileexplorer.core.common

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data object Empty : UiState<Nothing>
    data class Error(val reason: ErrorReason, val detail: String? = null) : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
}
