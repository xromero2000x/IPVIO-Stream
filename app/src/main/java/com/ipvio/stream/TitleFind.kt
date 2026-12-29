package com.ipvio.stream

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * T-687: movies and series for the search of the category page. The same look-up and the same rules as the search page (hidden and
 * private titles, one entry per title), without its channels, programmes, people and portal requests. One look-up at a time.
 */
internal object TitleFind {
    /** Hits of [text]; [made] = what they were made from, see [stamp]. */
    class Found(val text: String, val movies: List<Item>, val series: List<Item>, val made: List<Any>) {
        fun fits(text: String, now: List<Any>) = this.text == text && made.size == now.size && made.indices.all { made[it] === now[it] || made[it] is Int && made[it] == now[it] }
    }

    private val one = Mutex()

    fun stamp(): List<Any> = listOf(PlaylistStore.channels, HubHide.version, PrivateCats.version)

    suspend fun find(ctx: Context, text: String): Found = one.withLock {
        withContext(Dispatchers.Default) {
            val made = stamp()
            val raw = PlaylistStore.channels
            val stop: () -> Unit = { ensureActive() }
            val db = SearchDb.find(ctx, text, stop)
            var movies = db?.first.orEmpty()
            var series = db?.second.orEmpty()
            if (db != null) {
                // Titles that came from the portal later are only in memory (T-358)
                val later = LangVersions.foundIds() + StalkerMore.addedIds()
                if (later.isNotEmpty()) {
                    val (m, s, _) = StalkerFindLogic.laterHits(PrivateCats.visible(raw), later, text)
                    movies = StalkerFindLogic.withLater(movies, m, later) { it.id }
                    series = StalkerFindLogic.withLater(series, s, later) { it.id }
                }
            } else index(ctx, PrivateCats.visible(raw))?.find(text, stop)?.let { (m, s, _) -> movies = m; series = s }
            stop()
            Found(text, tidy(movies, text, stop), tidy(series, text, stop), made)
        }
    }

    private fun tidy(l: List<Item>, text: String, stop: () -> Unit): List<Item> {
        val once = LangVersions.merge(PlaylistLogic.firstPerKey(HubHide.filter(l)) { it.mk + "|" + it.lang })
        val best = FoundLogic.best(once, text, stop) { PosterCaptionLogic.name(it) }
        return TopRatedLogic.collapse(best, { it.tmdb }, { MetaRepo.cached(it)?.tmdbId ?: 0 }, { it.kind == Kind.SERIES })
    }

    /** The index of the search page (memory mode); null when it does not fit into the memory. */
    private fun index(ctx: Context, all: List<Item>): SearchIndex? {
        if (Mem.heapTight(0.6)) Mem.trim(ctx)
        return try { SearchCache.build(all) } catch (e: OutOfMemoryError) {
            Mem.trim(ctx)
            try { SearchCache.build(all) } catch (e2: OutOfMemoryError) { null }
        }
    }
}
