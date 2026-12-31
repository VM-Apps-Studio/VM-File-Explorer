package com.vm.fileexplorer.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import org.json.JSONArray
import androidx.datastore.preferences.preferencesDataStore
import com.vm.fileexplorer.core.ui.theme.AccentTheme
import com.vm.fileexplorer.core.ui.theme.AppLanguage
import com.vm.fileexplorer.core.ui.theme.TimeFormatOption
import com.vm.fileexplorer.core.ui.theme.TextSizeOption
import com.vm.fileexplorer.core.ui.theme.ThemeMode
import com.vm.fileexplorer.core.ui.theme.ThemePreferences
import com.vm.fileexplorer.feature.explorer.VirtualGroup
import com.vm.fileexplorer.data.filesystem.SortField
import com.vm.fileexplorer.data.filesystem.SortOrder
import com.vm.fileexplorer.data.filesystem.ViewMode
import androidx.datastore.preferences.core.intPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONObject
import java.security.MessageDigest
import com.vm.fileexplorer.core.ui.components.FileViewSpecs

private val Context.themeDataStore: DataStore<Preferences> by preferencesDataStore(name = "vm_theme_prefs")


data class ExplorerViewPrefs(
    val viewMode: ViewMode = ViewMode.LIST,
    val sortField: SortField = SortField.DATE,
    val sortOrder: SortOrder = SortOrder.DESCENDING,
    val showHidden: Boolean = false,
    val tabPaths: List<String> = emptyList(),
    val activeTabIndex: Int = 0,
    val isDualPane: Boolean = false,
    val secondaryPath: String = "",
    val sectionViewModes: Map<String, ViewMode> = emptyMap()
)

class ThemePreferencesDataStore(private val context: Context) {

    private object Keys {
        val MODE = stringPreferencesKey("theme_mode")
        val ACCENT = stringPreferencesKey("accent_theme")
        val AMOLED = booleanPreferencesKey("amoled_enabled")
        val TEXT_SIZE = stringPreferencesKey("text_size")
        val LANGUAGE = stringPreferencesKey("app_language")
        val TIME_FORMAT = stringPreferencesKey("time_format")
        val APP_LOCK_HASH = stringPreferencesKey("app_lock_pin_hash")
        val PRIVACY_PIN_HASH = stringPreferencesKey("privacy_pin_hash")
        val VIEW_MODE = stringPreferencesKey("explorer_view_mode")
        val SECTION_VIEW_MODES = stringPreferencesKey("explorer_section_view_modes")
        val SORT_FIELD = stringPreferencesKey("explorer_sort_field")
        val SORT_ORDER = stringPreferencesKey("explorer_sort_order")
        val SHOW_HIDDEN = booleanPreferencesKey("explorer_show_hidden")
        val TAB_PATHS = stringPreferencesKey("explorer_tab_paths")
        val ACTIVE_TAB_INDEX = intPreferencesKey("explorer_active_tab_index")
        val DUAL_PANE = booleanPreferencesKey("explorer_dual_pane")
        val SECONDARY_PATH = stringPreferencesKey("explorer_secondary_path")
        val FOLDER_COLORS = stringPreferencesKey("explorer_folder_colors")
        val PINNED_PATHS = stringSetPreferencesKey("explorer_pinned_paths")
        val CUSTOM_ORDERS = stringPreferencesKey("explorer_custom_orders")
        val VIRTUAL_GROUPS = stringPreferencesKey("explorer_virtual_groups")
    }

    val preferencesFlow: Flow<ThemePreferences> = context.themeDataStore.data.map { prefs ->
        prefs.toThemePreferences()
    }

    suspend fun getCurrent(): ThemePreferences = preferencesFlow.first()

    suspend fun setMode(mode: ThemeMode) {
        context.themeDataStore.edit { it[Keys.MODE] = mode.name }
    }

    suspend fun setAccent(accent: AccentTheme) {
        context.themeDataStore.edit { it[Keys.ACCENT] = accent.name }
    }

    suspend fun setAmoled(enabled: Boolean) {
        context.themeDataStore.edit { it[Keys.AMOLED] = enabled }
    }

    suspend fun setTextSize(option: TextSizeOption) {
        context.themeDataStore.edit { it[Keys.TEXT_SIZE] = option.name }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.themeDataStore.edit { it[Keys.LANGUAGE] = language.name }
    }

    suspend fun setTimeFormat(option: TimeFormatOption) {
        context.themeDataStore.edit { it[Keys.TIME_FORMAT] = option.name }
    }

    suspend fun setAppLockPin(pin: String?) {
        context.themeDataStore.edit { prefs ->
            if (pin.isNullOrEmpty()) prefs.remove(Keys.APP_LOCK_HASH)
            else prefs[Keys.APP_LOCK_HASH] = hashPin(pin)
        }
    }

    suspend fun setPrivacyPin(pin: String?) {
        context.themeDataStore.edit { prefs ->
            if (pin.isNullOrEmpty()) prefs.remove(Keys.PRIVACY_PIN_HASH)
            else prefs[Keys.PRIVACY_PIN_HASH] = hashPin(pin)
        }
    }

    companion object {
        fun hashPin(pin: String): String {
            val md = MessageDigest.getInstance("SHA-256")
            return md.digest(pin.toByteArray()).joinToString("") { "%02x".format(it) }
        }
    }


    suspend fun getExplorerViewPrefs(): ExplorerViewPrefs {
        val p = context.themeDataStore.data.first()
        val viewMode = FileViewSpecs.parseModeCompat(p[Keys.VIEW_MODE]) ?: ViewMode.LIST
        val sectionViewModes = p[Keys.SECTION_VIEW_MODES]?.let { raw ->
            runCatching {
                val obj = JSONObject(raw)
                buildMap {
                    obj.keys().forEach { key ->
                        FileViewSpecs.parseModeCompat(obj.optString(key))?.let { put(key, it) }
                    }
                }
            }.getOrNull()
        }.orEmpty()
        val sortField = p[Keys.SORT_FIELD]?.let { runCatching { SortField.valueOf(it) }.getOrNull() } ?: SortField.DATE
        val sortOrder = p[Keys.SORT_ORDER]?.let { runCatching { SortOrder.valueOf(it) }.getOrNull() } ?: SortOrder.DESCENDING
        val showHidden = p[Keys.SHOW_HIDDEN] ?: false
        val tabPaths = p[Keys.TAB_PATHS]?.split("\n")?.filter { it.isNotBlank() }.orEmpty()
        val activeIdx = p[Keys.ACTIVE_TAB_INDEX] ?: 0
        val isDualPane = p[Keys.DUAL_PANE] ?: false
        val secondaryPath = p[Keys.SECONDARY_PATH].orEmpty()
        return ExplorerViewPrefs(viewMode, sortField, sortOrder, showHidden, tabPaths, activeIdx, isDualPane, secondaryPath, sectionViewModes)
    }

    suspend fun saveExplorerViewSettings(
        viewMode: ViewMode,
        sortField: SortField,
        sortOrder: SortOrder,
        showHidden: Boolean,
        sectionViewModes: Map<String, ViewMode> = emptyMap()
    ) {
        context.themeDataStore.edit {
            it[Keys.VIEW_MODE] = viewMode.name
            it[Keys.SORT_FIELD] = sortField.name
            it[Keys.SORT_ORDER] = sortOrder.name
            it[Keys.SHOW_HIDDEN] = showHidden
            val json = JSONObject()
            sectionViewModes.forEach { (k, v) -> json.put(k, v.name) }
            it[Keys.SECTION_VIEW_MODES] = json.toString()
        }
    }

    suspend fun saveExplorerTabs(tabPaths: List<String>, activeTabIndex: Int) {
        context.themeDataStore.edit {
            it[Keys.TAB_PATHS] = tabPaths.joinToString("\n")
            it[Keys.ACTIVE_TAB_INDEX] = activeTabIndex
        }
    }

    suspend fun saveExplorerDualPane(isDualPane: Boolean, secondaryPath: String) {
        context.themeDataStore.edit {
            it[Keys.DUAL_PANE] = isDualPane
            it[Keys.SECONDARY_PATH] = secondaryPath
        }
    }


    val folderColorsFlow: Flow<Map<String, String>> = context.themeDataStore.data.map { prefs ->
        parseFolderColors(prefs[Keys.FOLDER_COLORS])
    }

    suspend fun setFolderColor(path: String, colorId: String?) {
        context.themeDataStore.edit { prefs ->
            val map = parseFolderColors(prefs[Keys.FOLDER_COLORS]).toMutableMap()
            if (colorId.isNullOrEmpty()) map.remove(path) else map[path] = colorId
            if (map.isEmpty()) prefs.remove(Keys.FOLDER_COLORS)
            else prefs[Keys.FOLDER_COLORS] = JSONObject(map as Map<*, *>).toString()
        }
    }

    private fun parseFolderColors(raw: String?): Map<String, String> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            buildMap {
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = obj.optString(k, "")
                    if (v.isNotEmpty()) put(k, v)
                }
            }
        }.getOrDefault(emptyMap())
    }

    val pinnedPathsFlow: Flow<Set<String>> = context.themeDataStore.data.map { prefs ->
        prefs[Keys.PINNED_PATHS] ?: emptySet()
    }

    suspend fun setPinnedPaths(paths: List<String>, pin: Boolean) {
        context.themeDataStore.edit { prefs ->
            val current = (prefs[Keys.PINNED_PATHS] ?: emptySet()).toMutableSet()
            if (pin) current.addAll(paths) else current.removeAll(paths.toSet())
            if (current.isEmpty()) prefs.remove(Keys.PINNED_PATHS) else prefs[Keys.PINNED_PATHS] = current
        }
    }

    val customOrdersFlow: Flow<Map<String, List<String>>> = context.themeDataStore.data.map { prefs ->
        parseCustomOrders(prefs[Keys.CUSTOM_ORDERS])
    }

    suspend fun setCustomOrder(parentPath: String, orderedPaths: List<String>) {
        context.themeDataStore.edit { prefs ->
            val map = parseCustomOrders(prefs[Keys.CUSTOM_ORDERS]).toMutableMap()
            if (orderedPaths.isEmpty()) map.remove(parentPath) else map[parentPath] = orderedPaths
            if (map.isEmpty()) {
                prefs.remove(Keys.CUSTOM_ORDERS)
            } else {
                val root = JSONObject()
                map.forEach { (k, v) -> root.put(k, JSONArray(v)) }
                prefs[Keys.CUSTOM_ORDERS] = root.toString()
            }
        }
    }

    private fun parseCustomOrders(raw: String?): Map<String, List<String>> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            buildMap {
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val arr = obj.optJSONArray(k) ?: continue
                    val list = buildList {
                        for (i in 0 until arr.length()) {
                            val v = arr.optString(i, "")
                            if (v.isNotEmpty()) add(v)
                        }
                    }
                    if (list.isNotEmpty()) put(k, list)
                }
            }
        }.getOrDefault(emptyMap())
    }

    val virtualGroupsFlow: Flow<List<VirtualGroup>> = context.themeDataStore.data.map { prefs ->
        parseVirtualGroups(prefs[Keys.VIRTUAL_GROUPS])
    }

    suspend fun saveVirtualGroups(groups: List<VirtualGroup>) {
        context.themeDataStore.edit { prefs ->
            if (groups.isEmpty()) {
                prefs.remove(Keys.VIRTUAL_GROUPS)
            } else {
                val arr = JSONArray()
                groups.forEach { g ->
                    val obj = JSONObject()
                    obj.put("id", g.id)
                    obj.put("parentPath", g.parentPath)
                    obj.put("name", g.name)
                    obj.put("itemPaths", JSONArray(g.itemPaths))
                    obj.put("isExpanded", g.isExpanded)
                    if (g.colorId != null) obj.put("colorId", g.colorId)
                    arr.put(obj)
                }
                prefs[Keys.VIRTUAL_GROUPS] = arr.toString()
            }
        }
    }

    private fun parseVirtualGroups(raw: String?): List<VirtualGroup> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id", "")
                    val parentPath = obj.optString("parentPath", "")
                    val name = obj.optString("name", "")
                    val pathsArr = obj.optJSONArray("itemPaths") ?: continue
                    val paths = buildList {
                        for (j in 0 until pathsArr.length()) {
                            val p = pathsArr.optString(j, "")
                            if (p.isNotEmpty()) add(p)
                        }
                    }
                    if (id.isNotEmpty() && parentPath.isNotEmpty() && name.isNotEmpty() && paths.isNotEmpty()) {
                        add(
                            VirtualGroup(
                                id = id,
                                parentPath = parentPath,
                                name = name,
                                itemPaths = paths,
                                isExpanded = obj.optBoolean("isExpanded", false),
                                colorId = obj.optString("colorId", "").ifEmpty { null }
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    suspend fun resetToDefaults() {
        context.themeDataStore.edit { it.clear() }
    }

    private fun Preferences.toThemePreferences(): ThemePreferences {
        val mode = this[Keys.MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
            ?: ThemeMode.SYSTEM
        val accent = this[Keys.ACCENT]?.let { runCatching { AccentTheme.valueOf(it) }.getOrNull() }
            ?: AccentTheme.BLUE
        val amoled = this[Keys.AMOLED] ?: false
        val textSize = this[Keys.TEXT_SIZE]?.let { runCatching { TextSizeOption.valueOf(it) }.getOrNull() }
            ?: TextSizeOption.DEFAULT
        val language = this[Keys.LANGUAGE]?.let { runCatching { AppLanguage.valueOf(it) }.getOrNull() }
            ?: AppLanguage.SYSTEM
        val timeFormat = this[Keys.TIME_FORMAT]?.let { runCatching { TimeFormatOption.valueOf(it) }.getOrNull() }
            ?: TimeFormatOption.HOUR_12
        val appLockPinHash = this[Keys.APP_LOCK_HASH].orEmpty()
        val privacyPinHash = this[Keys.PRIVACY_PIN_HASH].orEmpty()
        return ThemePreferences(
            mode = mode,
            accent = accent,
            amoled = amoled,
            textSize = textSize,
            language = language,
            timeFormat = timeFormat,
            appLockPinHash = appLockPinHash,
            privacyPinHash = privacyPinHash
        )
    }
}
