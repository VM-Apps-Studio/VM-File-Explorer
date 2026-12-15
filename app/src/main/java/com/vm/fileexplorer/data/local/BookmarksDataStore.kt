package com.vm.fileexplorer.data.local

import android.content.Context
import android.os.Environment
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.vm.fileexplorer.data.filesystem.BookmarkItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.io.File

private val Context.bookmarksDataStore: DataStore<Preferences> by preferencesDataStore(name = "vm_bookmarks")

class BookmarksDataStore(private val context: Context) {

    private val customBookmarksKey = stringSetPreferencesKey("custom_bookmarks")

    fun defaultBookmarks(): List<BookmarkItem> {
        val root = Environment.getExternalStorageDirectory()
        return listOf(
            BookmarkItem("Internal Storage", root.absolutePath, isDefault = true),
            BookmarkItem("Downloads", File(root, Environment.DIRECTORY_DOWNLOADS).absolutePath, isDefault = true),
            BookmarkItem("Documents", File(root, Environment.DIRECTORY_DOCUMENTS).absolutePath, isDefault = true),
            BookmarkItem("Pictures", File(root, Environment.DIRECTORY_PICTURES).absolutePath, isDefault = true),
            BookmarkItem("Music", File(root, Environment.DIRECTORY_MUSIC).absolutePath, isDefault = true),
            BookmarkItem("Movies", File(root, Environment.DIRECTORY_MOVIES).absolutePath, isDefault = true)
        )
    }

    val customBookmarksFlow: Flow<List<BookmarkItem>> = context.bookmarksDataStore.data.map { prefs ->
        val rawSet = prefs[customBookmarksKey] ?: emptySet()
        rawSet.mapNotNull { entry ->
            val parts = entry.split("||", limit = 2)
            if (parts.size == 2) BookmarkItem(label = parts[0], path = parts[1], isDefault = false) else null
        }.sortedBy { it.label.lowercase() }
    }

    suspend fun addBookmark(label: String, path: String) {
        val encoded = "${label.replace("||", " ")}||$path"
        context.bookmarksDataStore.edit { prefs ->
            val current = prefs[customBookmarksKey]?.toMutableSet() ?: mutableSetOf()
            current.removeAll { it.endsWith("||$path") }
            current.add(encoded)
            prefs[customBookmarksKey] = current
        }
    }

    suspend fun removeBookmark(path: String) {
        context.bookmarksDataStore.edit { prefs ->
            val current = prefs[customBookmarksKey]?.toMutableSet() ?: return@edit
            current.removeAll { it.endsWith("||$path") }
            prefs[customBookmarksKey] = current
        }
    }
}
