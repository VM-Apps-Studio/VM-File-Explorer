package com.vm.fileexplorer

import com.vm.fileexplorer.data.filesystem.FileCategory
import com.vm.fileexplorer.data.filesystem.SearchDateFilter
import com.vm.fileexplorer.data.filesystem.SearchFilter
import com.vm.fileexplorer.data.filesystem.SearchSizeFilter
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchFilterTest {

    @Test
    fun defaultFilterIsInactive() {
        assertFalse(SearchFilter().isActive)
    }

    @Test
    fun anyFilterOptionActivatesSearchFilter() {
        assertTrue(SearchFilter(categories = setOf(FileCategory.APK)).isActive)
        assertTrue(SearchFilter(sizeFilter = SearchSizeFilter.LARGE).isActive)
        assertTrue(SearchFilter(dateFilter = SearchDateFilter.TODAY).isActive)
        assertTrue(SearchFilter(searchInContent = true).isActive)
    }
}
