package com.ivypiger.dshmobile

import android.content.Context

/** Remembers only the last connection address; cookies and server data stay in the WebView. */
class ConnectionStore(context: Context) {
    private val preferences = context.getSharedPreferences("dsh_connection", Context.MODE_PRIVATE)

    fun load(): String? = preferences.getString(KEY_URL, null)?.let(ConnectionUrl::baseAddress)

    fun save(url: String) {
        val baseAddress = ConnectionUrl.baseAddress(url) ?: return
        preferences.edit().putString(KEY_URL, baseAddress).apply()
    }

    fun clear() {
        preferences.edit().remove(KEY_URL).apply()
    }

    private companion object {
        const val KEY_URL = "url"
    }
}
