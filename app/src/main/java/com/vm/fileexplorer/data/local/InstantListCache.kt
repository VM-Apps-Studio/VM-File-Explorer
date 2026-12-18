package com.vm.fileexplorer.data.local

import com.vm.fileexplorer.data.filesystem.DuplicateGroup
import com.vm.fileexplorer.data.filesystem.FileItem
import com.vm.fileexplorer.data.filesystem.StorageBreakdown
import com.vm.fileexplorer.feature.tools.InstalledAppItem
import java.util.Collections

/**
 * Lightweight thread-safe in-memory Stale-While-Revalidate (SWR) cache.
 * Enables instant 0ms first-paint for revisited folders, sidebar QuickFilters,
 * Apps Manager, Storage Analyzer, and Duplicate Finder while fresh data loads
 * silently in the background.
 */
object InstantListCache {

    private const val MAX_FOLDER_ENTRIES = 60

    private val folderAndFilterCache: MutableMap<String, List<FileItem>> =
        Collections.synchronizedMap(
            object : LinkedHashMap<String, List<FileItem>>(32, 0.75f, true) {
                override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<FileItem>>?): Boolean {
                    return size > MAX_FOLDER_ENTRIES
                }
            }
        )

    @Volatile
    var cachedApps: List<InstalledAppItem>? = null

    @Volatile
    var cachedStorageBreakdown: StorageBreakdown? = null

    @Volatile
    var cachedDuplicates: List<DuplicateGroup>? = null

    fun getList(key: String): List<FileItem>? = folderAndFilterCache[key]

    fun putList(key: String, items: List<FileItem>) {
        if (items.isNotEmpty()) {
            folderAndFilterCache[key] = items
        } else {
            folderAndFilterCache.remove(key)
        }
    }

    fun invalidate(key: String) {
        folderAndFilterCache.remove(key)
    }
}
