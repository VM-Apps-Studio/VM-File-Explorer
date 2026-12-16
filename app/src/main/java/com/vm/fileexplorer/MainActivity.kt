package com.vm.fileexplorer

import android.app.Activity
import android.content.ClipData
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.FileProvider
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vm.fileexplorer.core.navigation.VmNavHost
import com.vm.fileexplorer.core.ui.theme.AppLanguage
import com.vm.fileexplorer.core.ui.theme.LocalVmColors
import com.vm.fileexplorer.core.ui.theme.VmFileExplorerTheme
import com.vm.fileexplorer.feature.settings.AppLockScreen
import kotlinx.coroutines.runBlocking
import java.io.File

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val isPickerMode = intent?.action == Intent.ACTION_GET_CONTENT ||
            intent?.action == Intent.ACTION_OPEN_DOCUMENT

        val container = (application as App).container
        // Load saved theme synchronously before first frame to prevent theme flash (CORE §3.10)
        val initialPrefs = runBlocking { container.preferencesRepository.getInitialPreferences() }
        applyLocale(initialPrefs.language)

        setContent {
            val prefs by container.preferencesRepository.themePreferences
                .collectAsStateWithLifecycle(initialValue = initialPrefs)

            LaunchedEffect(prefs.language) {
                applyLocale(prefs.language)
            }

            var unlocked by remember { mutableStateOf(!initialPrefs.isAppLockEnabled) }

            VmFileExplorerTheme(preferences = prefs) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = LocalVmColors.current.background
                ) {
                    if (prefs.isAppLockEnabled && !unlocked) {
                        AppLockScreen(
                            expectedPinHash = prefs.appLockPinHash,
                            onUnlocked = { unlocked = true }
                        )
                    } else {
                        VmNavHost(
                            container = container,
                            isPickerMode = isPickerMode,
                            onPickFiles = { paths -> returnPickedFiles(paths) }
                        )
                    }
                }
            }
        }
    }

    private fun returnPickedFiles(paths: List<String>) {
        val authority = "${packageName}.fileprovider"
        val uris = paths.mapNotNull { path ->
            val file = File(path)
            if (!file.exists() || !file.isFile) null
            else runCatching { FileProvider.getUriForFile(this, authority, file) }.getOrNull()
        }
        if (uris.isEmpty()) return

        val resultIntent = Intent().apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (uris.size == 1) {
                data = uris.first()
            } else {
                val clip = ClipData.newUri(contentResolver, "Selected files", uris.first())
                uris.drop(1).forEach { clip.addItem(ClipData.Item(it)) }
                clipData = clip
            }
        }
        setResult(Activity.RESULT_OK, resultIntent)
        finish()
    }

    private fun applyLocale(language: AppLanguage) {
        val locales = if (language.tag == null) {
            LocaleListCompat.getEmptyLocaleList()
        } else {
            LocaleListCompat.forLanguageTags(language.tag)
        }
        if (AppCompatDelegate.getApplicationLocales() != locales) {
            AppCompatDelegate.setApplicationLocales(locales)
        }
    }
}
