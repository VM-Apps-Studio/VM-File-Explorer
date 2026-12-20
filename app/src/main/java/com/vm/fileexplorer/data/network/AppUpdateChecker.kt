package com.vm.fileexplorer.data.network

import com.vm.fileexplorer.core.common.AppResult
import com.vm.fileexplorer.core.common.ErrorReason
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class AppUpdateInfo(
    val appKey: String,
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val notes: String
)

object AppUpdateChecker {
    const val APP_KEY = "vm-file-explorer"
    const val VERSIONS_URL =
        "https://raw.githubusercontent.com/VM-Apps-Studio/vm-app-releases/main/versions.json"

    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 15_000

    private val INTERNAL_FILE_REF_REGEX = Regex(
        """\b[\w.-]+\.(?:kt|kts|java|xml|gradle|ya?ml|json|pro|md|sh)\b""",
        RegexOption.IGNORE_CASE
    )
    private val INTERNAL_COMMIT_PREFIX_REGEX = Regex(
        """^(?:update\s+[\w-]+\s*:|auto[- ]?update\b|bump\s+version\b|merge\s+(?:pull\s+request|branch)\b|chore\s*[:(]|ci\s*[:(]|refactor\s*[:(])""",
        RegexOption.IGNORE_CASE
    )

    /**
     * Filters out raw developer git commit messages and source file lists so end users
     * only see clean, human-readable release notes in the App Update dialog.
     */
    fun formatUserFacingNotes(rawNotes: String): String {
        val cleaned = rawNotes.trim()
        if (cleaned.isEmpty()) return ""
        val meaningfulLines = cleaned.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .filterNot { line ->
                INTERNAL_COMMIT_PREFIX_REGEX.containsMatchIn(line) ||
                    INTERNAL_FILE_REF_REGEX.containsMatchIn(line)
            }
            .toList()
        return meaningfulLines.joinToString("\n")
    }

    fun isUpdateAvailable(currentVersionCode: Int, remote: AppUpdateInfo): Boolean =
        remote.versionCode > currentVersionCode && remote.apkUrl.startsWith("https://")

    fun parseUpdateInfo(json: String, appKey: String = APP_KEY): AppUpdateInfo? {
        if (json.isBlank()) return null
        val keyRegex = Regex("\"${Regex.escape(appKey)}\"\\s*:\\s*\\{([^}]*)\\}", RegexOption.DOT_MATCHES_ALL)
        val block = keyRegex.find(json)?.groupValues?.getOrNull(1) ?: return null

        val code = Regex("\"versionCode\"\\s*:\\s*(\\d+)")
            .find(block)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: return null
        val name = extractJsonString(block, "versionName") ?: return null
        val apkUrl = extractJsonString(block, "apkUrl") ?: return null
        val notes = extractJsonString(block, "notes").orEmpty()

        return AppUpdateInfo(
            appKey = appKey,
            versionCode = code,
            versionName = name,
            apkUrl = apkUrl,
            notes = notes
        )
    }

    private fun extractJsonString(block: String, field: String): String? {
        val match = Regex("\"${Regex.escape(field)}\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"")
            .find(block)?.groupValues?.getOrNull(1) ?: return null
        return match
            .replace("\\n", "\n")
            .replace("\\\"", "\"")
            .replace("\\\\", "\\")
    }

    suspend fun checkForUpdate(
        versionsUrl: String = VERSIONS_URL,
        appKey: String = APP_KEY
    ): AppResult<AppUpdateInfo> = withContext(Dispatchers.IO) {
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(versionsUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                requestMethod = "GET"
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Cache-Control", "no-cache")
            }
            val code = conn.responseCode
            if (code == HttpURLConnection.HTTP_NOT_FOUND) {
                return@withContext AppResult.Failure(ErrorReason.NOT_FOUND, "RELEASE_CHANNEL_NOT_READY")
            }
            if (code !in 200..299) {
                return@withContext AppResult.Failure(ErrorReason.IO_ERROR, "HTTP $code")
            }
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val info = parseUpdateInfo(body, appKey)
                ?: return@withContext AppResult.Failure(ErrorReason.NOT_FOUND, "APP_ENTRY_NOT_FOUND")
            AppResult.Success(info)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            AppResult.Failure(ErrorReason.IO_ERROR, e.message)
        } finally {
            conn?.disconnect()
        }
    }

    suspend fun downloadApk(
        apkUrl: String,
        destFile: File,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit = { _, _ -> }
    ): AppResult<File> = withContext(Dispatchers.IO) {
        val partFile = File(destFile.parentFile, "${destFile.name}.part")
        var conn: HttpURLConnection? = null
        try {
            destFile.parentFile?.mkdirs()
            if (partFile.exists()) partFile.delete()
            conn = (URL(apkUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = 30_000
                requestMethod = "GET"
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                return@withContext AppResult.Failure(ErrorReason.IO_ERROR, "HTTP $code")
            }
            val totalBytes = conn.contentLengthLong
            var downloaded = 0L
            BufferedInputStream(conn.inputStream).use { input ->
                FileOutputStream(partFile).use { output ->
                    val buffer = ByteArray(32 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        onProgress(downloaded, totalBytes)
                    }
                    output.fd.sync()
                }
            }
            if (!partFile.exists() || partFile.length() == 0L) {
                partFile.delete()
                return@withContext AppResult.Failure(ErrorReason.IO_ERROR, "Downloaded APK is empty")
            }
            if (destFile.exists()) destFile.delete()
            check(partFile.renameTo(destFile)) { "Could not finalize APK file" }
            AppResult.Success(destFile)
        } catch (ce: CancellationException) {
            partFile.delete()
            throw ce
        } catch (e: Exception) {
            partFile.delete()
            AppResult.Failure(ErrorReason.IO_ERROR, e.message)
        } finally {
            conn?.disconnect()
        }
    }
}
