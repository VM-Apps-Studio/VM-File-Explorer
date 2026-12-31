package com.vm.fileexplorer.core.ui.components

import com.vm.fileexplorer.data.filesystem.FileCategory
import com.vm.fileexplorer.data.filesystem.QuickFilter
import com.vm.fileexplorer.data.filesystem.ViewMode

/**
 * Single central source of truth for file/folder list and grid presentation.
 * Controls ONLY Explorer list/grid items and thumbnail decode resolution — never
 * dialogs, popups, dropdowns, bottom sheets, or settings screens.
 */
data class FileViewSpec(
    val mode: ViewMode,
    val isGrid: Boolean,
    val isCompact: Boolean,
    val isDetails: Boolean,
    val isGallery: Boolean,
    val gridMinSizeDp: Int,
    val listIconDp: Int,
    val thumbnailPx: Int,
    val showGridSubtitle: Boolean,
    val gridTilePaddingDp: Int
) {
    fun mediaAspectRatio(category: FileCategory): Float = when {
        isGallery && category == FileCategory.VIDEO -> 16f / 10f
        isGallery -> 1f
        mode == ViewMode.GRID_LARGE && category == FileCategory.VIDEO -> 16f / 10f
        mode == ViewMode.GRID_LARGE -> 1.15f
        else -> 1f
    }
}

object FileViewSpecs {
    val allModes: List<ViewMode> = listOf(
        ViewMode.COMPACT,
        ViewMode.LIST,
        ViewMode.DETAILS,
        ViewMode.GRID_SMALL,
        ViewMode.GRID_LARGE,
        ViewMode.GALLERY
    )

    private val specs: Map<ViewMode, FileViewSpec> = mapOf(
        ViewMode.COMPACT to FileViewSpec(
            mode = ViewMode.COMPACT,
            isGrid = false,
            isCompact = true,
            isDetails = false,
            isGallery = false,
            gridMinSizeDp = 112,
            listIconDp = 30,
            thumbnailPx = 144,
            showGridSubtitle = false,
            gridTilePaddingDp = 8
        ),
        ViewMode.LIST to FileViewSpec(
            mode = ViewMode.LIST,
            isGrid = false,
            isCompact = false,
            isDetails = false,
            isGallery = false,
            gridMinSizeDp = 112,
            listIconDp = 36,
            thumbnailPx = 144,
            showGridSubtitle = false,
            gridTilePaddingDp = 8
        ),
        ViewMode.DETAILS to FileViewSpec(
            mode = ViewMode.DETAILS,
            isGrid = false,
            isCompact = false,
            isDetails = true,
            isGallery = false,
            gridMinSizeDp = 112,
            listIconDp = 52,
            thumbnailPx = 224,
            showGridSubtitle = false,
            gridTilePaddingDp = 8
        ),
        ViewMode.GRID_SMALL to FileViewSpec(
            mode = ViewMode.GRID_SMALL,
            isGrid = true,
            isCompact = false,
            isDetails = false,
            isGallery = false,
            gridMinSizeDp = 112,
            listIconDp = 36,
            thumbnailPx = 224,
            showGridSubtitle = true,
            gridTilePaddingDp = 8
        ),
        ViewMode.GRID_LARGE to FileViewSpec(
            mode = ViewMode.GRID_LARGE,
            isGrid = true,
            isCompact = false,
            isDetails = false,
            isGallery = false,
            gridMinSizeDp = 160,
            listIconDp = 44,
            thumbnailPx = 384,
            showGridSubtitle = true,
            gridTilePaddingDp = 8
        ),
        ViewMode.GALLERY to FileViewSpec(
            mode = ViewMode.GALLERY,
            isGrid = true,
            isCompact = false,
            isDetails = false,
            isGallery = true,
            gridMinSizeDp = 148,
            listIconDp = 44,
            thumbnailPx = 480,
            showGridSubtitle = false,
            gridTilePaddingDp = 4
        )
    )

    fun forMode(mode: ViewMode): FileViewSpec = specs.getValue(mode)

    fun nextMode(current: ViewMode): ViewMode {
        val idx = allModes.indexOf(current).coerceAtLeast(0)
        return allModes[(idx + 1) % allModes.size]
    }

    fun scopeKeyFor(path: String): String? = QuickFilter.fromVirtualPath(path)?.name

    fun defaultModeForScope(scopeKey: String?): ViewMode? = when (scopeKey) {
        QuickFilter.VIDEO.name -> ViewMode.GRID_LARGE
        QuickFilter.IMAGE.name -> ViewMode.GALLERY
        QuickFilter.DOCUMENT.name -> ViewMode.DETAILS
        QuickFilter.RECENT.name -> ViewMode.DETAILS
        QuickFilter.AUDIO.name -> ViewMode.LIST
        QuickFilter.APK.name -> ViewMode.GRID_SMALL
        QuickFilter.ARCHIVE.name -> ViewMode.LIST
        else -> null
    }

    fun resolveMode(
        path: String,
        globalMode: ViewMode,
        sectionModes: Map<String, ViewMode>
    ): ViewMode {
        sectionModes[path]?.let { return it }
        val scope = scopeKeyFor(path) ?: return globalMode
        return sectionModes[scope] ?: defaultModeForScope(scope) ?: globalMode
    }

    fun parseModeCompat(raw: String?): ViewMode? {
        if (raw.isNullOrBlank()) return null
        if (raw == "GRID") return ViewMode.GRID_SMALL
        return runCatching { ViewMode.valueOf(raw) }.getOrNull()
    }
}
