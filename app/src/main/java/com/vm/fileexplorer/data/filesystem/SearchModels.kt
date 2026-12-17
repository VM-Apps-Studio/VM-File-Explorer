package com.vm.fileexplorer.data.filesystem

enum class SearchSizeFilter(val minBytes: Long?, val maxBytes: Long?) {
    ALL(null, null),
    SMALL(null, 1L * 1024 * 1024),
    MEDIUM(1L * 1024 * 1024, 50L * 1024 * 1024),
    LARGE(50L * 1024 * 1024, null)
}

enum class SearchDateFilter(val withinMs: Long?) {
    ALL(null),
    TODAY(24L * 60 * 60 * 1000),
    WEEK(7L * 24 * 60 * 60 * 1000),
    MONTH(30L * 24 * 60 * 60 * 1000)
}

data class SearchFilter(
    val categories: Set<FileCategory> = emptySet(),
    val sizeFilter: SearchSizeFilter = SearchSizeFilter.ALL,
    val dateFilter: SearchDateFilter = SearchDateFilter.ALL,
    val searchInContent: Boolean = false
) {
    val isActive: Boolean
        get() = categories.isNotEmpty() ||
            sizeFilter != SearchSizeFilter.ALL ||
            dateFilter != SearchDateFilter.ALL ||
            searchInContent
}
