package com.quarkmovietv.app.data.prefs

import android.content.Context
import com.quarkmovietv.app.data.model.CustomSearchSource
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class AppPrefs(context: Context) {
    private val prefs = context.getSharedPreferences("quark_movie_tv_prefs", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    companion object {
        private const val KEY_COOKIE = "quark_cookie"
        private const val KEY_USER_NICKNAME = "quark_user_nickname"
        private const val KEY_SAVE_DIR_FID = "save_dir_fid"
        private const val KEY_SAVE_DIR_NAME = "save_dir_name"
        private const val KEY_PLAYER_PKG = "target_player_pkg"
        private const val KEY_SEARCH_HISTORY = "search_history"
        private const val KEY_CUSTOM_SOURCES = "custom_search_sources"
        private const val KEY_AUTO_FILTER_ADS = "auto_filter_ads"

        const val DEFAULT_QUARK_TV_PKG = "com.quark.yun.tv"

        val DEFAULT_PANSOU_SOURCES = listOf(
            CustomSearchSource(
                id = "pansou_public_1",
                name = "PanSou 公开节点",
                apiUrl = "https://so.252035.xyz/api/search",
                enabled = true
            )
        )
    }

    var quarkCookie: String
        get() = prefs.getString(KEY_COOKIE, "") ?: ""
        set(value) = prefs.edit().putString(KEY_COOKIE, value.trim()).apply()

    var cachedNickname: String
        get() = prefs.getString(KEY_USER_NICKNAME, "") ?: ""
        set(value) = prefs.edit().putString(KEY_USER_NICKNAME, value).apply()

    var saveDirFid: String
        get() = prefs.getString(KEY_SAVE_DIR_FID, "0") ?: "0"
        set(value) = prefs.edit().putString(KEY_SAVE_DIR_FID, value).apply()

    var saveDirName: String
        get() = prefs.getString(KEY_SAVE_DIR_NAME, "网盘根目录") ?: "网盘根目录"
        set(value) = prefs.edit().putString(KEY_SAVE_DIR_NAME, value).apply()

    var targetPlayerPackage: String
        get() = prefs.getString(KEY_PLAYER_PKG, DEFAULT_QUARK_TV_PKG) ?: DEFAULT_QUARK_TV_PKG
        set(value) = prefs.edit().putString(KEY_PLAYER_PKG, value).apply()

    var autoFilterAds: Boolean
        get() = prefs.getBoolean(KEY_AUTO_FILTER_ADS, true)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_FILTER_ADS, value).apply()

    fun getSearchHistory(): List<String> {
        val raw = prefs.getString(KEY_SEARCH_HISTORY, null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<String>>(raw) }.getOrDefault(emptyList())
    }

    fun addSearchHistory(keyword: String) {
        val cleaned = keyword.trim()
        if (cleaned.isEmpty()) return
        val current = getSearchHistory().toMutableList()
        current.remove(cleaned)
        current.add(0, cleaned)
        val trimmed = current.take(12)
        prefs.edit().putString(KEY_SEARCH_HISTORY, json.encodeToString(trimmed)).apply()
    }

    fun clearSearchHistory() {
        prefs.edit().remove(KEY_SEARCH_HISTORY).apply()
    }

    fun getCustomSources(): List<CustomSearchSource> {
        val raw = prefs.getString(KEY_CUSTOM_SOURCES, null) ?: return DEFAULT_PANSOU_SOURCES
        return runCatching { json.decodeFromString<List<CustomSearchSource>>(raw) }
            .getOrDefault(DEFAULT_PANSOU_SOURCES)
    }

    fun saveCustomSources(sources: List<CustomSearchSource>) {
        prefs.edit().putString(KEY_CUSTOM_SOURCES, json.encodeToString(sources)).apply()
    }

    fun addCustomSource(name: String, apiUrl: String) {
        val cleanUrl = apiUrl.trim().trimEnd('/')
        if (cleanUrl.isEmpty()) return
        val current = getCustomSources().toMutableList()
        if (current.none { it.apiUrl.equals(cleanUrl, ignoreCase = true) }) {
            current.add(
                0,
                CustomSearchSource(
                    id = "custom_${System.currentTimeMillis()}",
                    name = name.ifBlank { "自定义源" },
                    apiUrl = cleanUrl,
                    enabled = true
                )
            )
            saveCustomSources(current)
        }
    }

    fun removeCustomSource(id: String) {
        val updated = getCustomSources().filterNot { it.id == id }
        saveCustomSources(updated)
    }

    fun clearAuth() {
        prefs.edit()
            .remove(KEY_COOKIE)
            .remove(KEY_USER_NICKNAME)
            .apply()
    }
}
