package com.kepler.todo.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONTokener

data class EmojiEntry(val emoji: String, val name: String)
data class EmojiGroup(val name: String, val slug: String, val emojis: List<EmojiEntry>)

/**
 * Complete Unicode emoji set loaded from assets/emojis.json in the same
 * conventional order and categories as the desktop app.
 */
object EmojiCatalog {
    @Volatile
    private var cached: List<EmojiGroup>? = null

    fun load(context: Context): List<EmojiGroup> {
        cached?.let { return it }
        synchronized(this) {
            cached?.let { return it }
            val groups = ArrayList<EmojiGroup>()
            context.applicationContext.assets.open("emojis.json").bufferedReader(Charsets.UTF_8).use { reader ->
                val root = JSONTokener(reader.readText()).nextValue() as JSONArray
                for (i in 0 until root.length()) {
                    val g = root.getJSONObject(i)
                    val arr = g.getJSONArray("emojis")
                    val entries = ArrayList<EmojiEntry>(arr.length())
                    for (j in 0 until arr.length()) {
                        val e = arr.getJSONObject(j)
                        entries.add(EmojiEntry(e.getString("emoji"), e.getString("name")))
                    }
                    groups.add(EmojiGroup(g.getString("name"), g.getString("slug"), entries))
                }
            }
            cached = groups
            return groups
        }
    }
}
