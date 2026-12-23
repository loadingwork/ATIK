package com.kelompok7.atik

import android.content.Context
import com.kelompok7.atik.auth.data.AuthSessionStore

/** Menyimpan daftar ID acara favorit per pengguna di perangkat. */
object FavoritesStore {

    private fun prefs(context: Context) =
        context.getSharedPreferences("atik_favorites", Context.MODE_PRIVATE)

    private fun key(): String {
        val uid = runCatching { AuthSessionStore.requireValidSession().userId }.getOrDefault("guest")
        return "fav_$uid"
    }

    fun getIds(context: Context): Set<Int> {
        val raw = prefs(context).getStringSet(key(), emptySet()).orEmpty()
        return raw.mapNotNull { it.toIntOrNull() }.toSet()
    }

    fun isFavorite(context: Context, eventId: Int): Boolean =
        eventId > 0 && getIds(context).contains(eventId)

    fun toggle(context: Context, eventId: Int): Boolean {
        if (eventId <= 0) return false
        val current = getIds(context).toMutableSet()
        val added = if (current.contains(eventId)) {
            current.remove(eventId)
            false
        } else {
            current.add(eventId)
            true
        }
        prefs(context).edit()
            .putStringSet(key(), current.map { it.toString() }.toSet())
            .apply()
        return added
    }
}
