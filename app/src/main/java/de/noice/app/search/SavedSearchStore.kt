@file:Suppress("ForEachOnRange", "MaxLineLength")

package de.noice.app.search

import android.content.Context
import de.noice.app.data.EntryKind
import de.noice.app.data.SpeechLanguage
import de.noice.app.data.TaskState
import org.json.JSONArray
import org.json.JSONObject

data class SavedSearch(val name: String, val query: String, val facets: SearchFacets)

/** Versioned UI preference only: deliberately absent from Room, backup and desktop sync. */
class SavedSearchStore(context: Context) {
    private val preferences = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)

    fun load(): List<SavedSearch> = runCatching {
        val root = JSONObject(preferences.getString(KEY, "") ?: return emptyList())
        if (root.optInt("version") != VERSION) return emptyList()
        val names = HashSet<String>()
        (0 until root.getJSONArray("items").length()).mapNotNull { index ->
            root.getJSONArray("items").optJSONObject(index)?.let { item ->
                val name = item.optString("name").trim().take(MAX_NAME_LENGTH)
                val query = item.optString("query").trim().take(MAX_QUERY_LENGTH)
                if (name.isBlank() || !names.add(name)) null else SavedSearch(name, query, decode(item))
            }
        }.take(MAX_ITEMS)
    }.getOrDefault(emptyList())

    fun save(values: List<SavedSearch>) {
        val items = JSONArray()
        values.take(MAX_ITEMS).forEach { value ->
            val name = value.name.trim().take(MAX_NAME_LENGTH)
            if (name.isNotBlank()) items.put(encode(value.copy(name = name, query = value.query.trim().take(MAX_QUERY_LENGTH))))
        }
        preferences.edit().putString(KEY, JSONObject().put("version", VERSION).put("items", items).toString()).apply()
    }

    private fun encode(value: SavedSearch) = JSONObject().apply {
        put("name", value.name); put("query", value.query); put("favorites", value.facets.favoritesOnly)
        put("archived", value.facets.includeArchived)
        put("kinds", JSONArray(value.facets.kinds.map { it.name }))
        put("languages", JSONArray(value.facets.languages.map { it.name }))
        put("states", JSONArray(value.facets.taskStates.map { it.name }))
        put("tags", JSONArray(value.facets.tags.map(SearchText::normalize).filter(String::isNotBlank)))
    }

    private fun decode(item: JSONObject) = SearchFacets(
        kinds = enumSet(item.optJSONArray("kinds"), EntryKind::valueOf),
        languages = enumSet(item.optJSONArray("languages"), SpeechLanguage::valueOf),
        taskStates = enumSet(item.optJSONArray("states"), TaskState::valueOf),
        tags = stringSet(item.optJSONArray("tags")).map(SearchText::normalize).filter(String::isNotBlank).toSet(),
        favoritesOnly = item.optBoolean("favorites"), includeArchived = item.optBoolean("archived"),
    )

    private fun stringSet(array: JSONArray?) = buildSet { array?.let { a -> (0 until a.length()).forEach { add(a.optString(it)) } } }
    private inline fun <reified T : Enum<T>> enumSet(array: JSONArray?, parse: (String) -> T) = buildSet {
        array?.let { a -> (0 until a.length()).forEach { runCatching { add(parse(a.getString(it))) } } }
    }
    private companion object { const val PREFERENCES = "saved_searches"; const val KEY = "v1"; const val VERSION = 1; const val MAX_ITEMS = 20; const val MAX_NAME_LENGTH = 60; const val MAX_QUERY_LENGTH = 500 }
}
