package com.jellio.tv.ui.home

// Library items first, then TMDB/virtual ones; unplayed only, deduped by id and TMDB id.
internal fun <T> mergeSeasonalItems(
    library: List<T>,
    virtual: List<T>,
    exclude: Set<String>,
    limit: Int,
    id: (T) -> String,
    tmdb: (T) -> String?,
    played: (T) -> Boolean,
): List<T> {
    val seenIds = HashSet<String>()
    val seenTmdb = HashSet<String>()
    val out = ArrayList<T>()
    for (item in library.asSequence() + virtual.asSequence()) {
        if (out.size >= limit) break
        val itemId = id(item)
        if (played(item) || itemId in exclude) continue
        val tmdbId = tmdb(item)?.takeIf { it.isNotBlank() }
        if (itemId in seenIds || (tmdbId != null && tmdbId in seenTmdb)) continue
        seenIds.add(itemId)
        if (tmdbId != null) seenTmdb.add(tmdbId)
        out.add(item)
    }
    return out
}
