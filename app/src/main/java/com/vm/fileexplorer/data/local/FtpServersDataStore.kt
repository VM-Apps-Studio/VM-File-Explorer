package com.vm.fileexplorer.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.Base64
import java.util.UUID

private val Context.ftpServersDataStore: DataStore<Preferences> by preferencesDataStore(name = "vm_ftp_servers")

data class SavedFtpServer(
    val id: String = UUID.randomUUID().toString(),
    val label: String,
    val host: String,
    val port: Int = 21,
    val username: String = "anonymous",
    val password: String = ""
) {
    val displayTitle: String
        get() = label.trim().ifEmpty { host.trim() }

    companion object {
        private fun enc(value: String): String =
            Base64.getUrlEncoder().withoutPadding().encodeToString(value.toByteArray(Charsets.UTF_8))

        private fun dec(value: String): String =
            String(Base64.getUrlDecoder().decode(value), Charsets.UTF_8)

        fun encodeList(servers: List<SavedFtpServer>): String =
            servers.joinToString("\n") { s ->
                listOf(
                    enc(s.id),
                    enc(s.label),
                    enc(s.host),
                    s.port.toString(),
                    enc(s.username),
                    enc(s.password)
                ).joinToString("|")
            }

        fun decodeList(raw: String): List<SavedFtpServer> {
            if (raw.isBlank()) return emptyList()
            return raw.lineSequence()
                .mapNotNull { line ->
                    val parts = line.split("|")
                    if (parts.size < 5) return@mapNotNull null
                    runCatching {
                        SavedFtpServer(
                            id = dec(parts[0]),
                            label = dec(parts[1]),
                            host = dec(parts[2]),
                            port = parts[3].toIntOrNull()?.coerceIn(1, 65535) ?: 21,
                            username = dec(parts[4]),
                            password = if (parts.size >= 6) dec(parts[5]) else ""
                        )
                    }.getOrNull()
                }
                .filter { it.host.isNotBlank() }
                .sortedBy { it.displayTitle.lowercase() }
                .toList()
        }
    }
}

class FtpServersDataStore(private val context: Context) {

    private val serversKey = stringPreferencesKey("saved_servers_v1")

    val serversFlow: Flow<List<SavedFtpServer>> = context.ftpServersDataStore.data.map { prefs ->
        SavedFtpServer.decodeList(prefs[serversKey].orEmpty())
    }

    suspend fun saveServer(server: SavedFtpServer) {
        context.ftpServersDataStore.edit { prefs ->
            val current = SavedFtpServer.decodeList(prefs[serversKey].orEmpty()).toMutableList()
            val normalizedHost = server.host.trim()
            val normalizedUser = server.username.trim().ifEmpty { "anonymous" }
            current.removeAll {
                it.id == server.id ||
                    (it.host.equals(normalizedHost, ignoreCase = true) &&
                        it.port == server.port &&
                        it.username == normalizedUser)
            }
            current.add(
                server.copy(
                    label = server.label.trim(),
                    host = normalizedHost,
                    username = normalizedUser
                )
            )
            prefs[serversKey] = SavedFtpServer.encodeList(current)
        }
    }

    suspend fun deleteServer(id: String) {
        context.ftpServersDataStore.edit { prefs ->
            val current = SavedFtpServer.decodeList(prefs[serversKey].orEmpty())
                .filterNot { it.id == id }
            prefs[serversKey] = SavedFtpServer.encodeList(current)
        }
    }
}
