package com.dockit.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

class RecentStore(context: Context) {

    private val prefs = context.getSharedPreferences("dockit_recents", Context.MODE_PRIVATE)
    private val _files = MutableStateFlow(load())
    val files: StateFlow<List<RecentFile>> = _files.asStateFlow()

    @Synchronized
    fun add(tool: ToolKind, file: SavedFile) {
        val item = RecentFile(
            uri = file.uri.toString(),
            name = file.name,
            mime = file.mime,
            sizeBytes = file.sizeBytes,
            tool = tool.key,
            timestamp = System.currentTimeMillis(),
        )
        val next = (listOf(item) + _files.value.filterNot { it.uri == item.uri }).take(40)
        _files.value = next
        prefs.edit().putString(KEY, encode(next).toString()).apply()
    }

    private fun load(): List<RecentFile> {
        val raw = prefs.getString(KEY, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val o = array.getJSONObject(i)
                    add(
                        RecentFile(
                            uri = o.getString("uri"),
                            name = o.getString("name"),
                            mime = o.optString("mime", "application/pdf"),
                            sizeBytes = o.optLong("size", 0L),
                            tool = o.optString("tool", ToolKind.Merge.key),
                            timestamp = o.optLong("timestamp", 0L),
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun encode(items: List<RecentFile>): JSONArray {
        val array = JSONArray()
        items.forEach { item ->
            array.put(
                JSONObject().apply {
                    put("uri", item.uri)
                    put("name", item.name)
                    put("mime", item.mime)
                    put("size", item.sizeBytes)
                    put("tool", item.tool)
                    put("timestamp", item.timestamp)
                }
            )
        }
        return array
    }

    private companion object {
        const val KEY = "items"
    }
}
