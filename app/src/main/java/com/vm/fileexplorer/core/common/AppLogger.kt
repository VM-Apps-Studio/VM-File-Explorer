package com.vm.fileexplorer.core.common

import android.util.Log
import com.vm.fileexplorer.BuildConfig

object AppLogger {
    private const val PREFIX = "VmFileExplorer"

    fun d(tag: String, message: String) {
        if (BuildConfig.DEBUG) {
            runCatching { Log.d("$PREFIX:$tag", message) }
        }
    }

    fun w(tag: String, message: String, throwable: Throwable? = null) {
        if (BuildConfig.DEBUG) {
            runCatching { Log.w("$PREFIX:$tag", message, throwable) }
        }
    }

    fun e(tag: String, message: String, throwable: Throwable? = null) {
        runCatching { Log.e("$PREFIX:$tag", message, throwable) }
    }
}
