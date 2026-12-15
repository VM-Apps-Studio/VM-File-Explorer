package com.vm.fileexplorer.core.common

sealed interface AppResult<out T> {
    data class Success<T>(val data: T) : AppResult<T>
    data class Failure(val reason: ErrorReason, val detail: String? = null) : AppResult<Nothing>
}

enum class ErrorReason {
    PERMISSION_DENIED,
    NOT_FOUND,
    IO_ERROR,
    INVALID_INPUT,
    UNKNOWN
}
