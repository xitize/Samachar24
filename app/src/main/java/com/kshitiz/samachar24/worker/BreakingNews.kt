package com.kshitiz.samachar24.worker

import com.kshitiz.samachar24.data.local.entity.NewsItem
import com.kshitiz.samachar24.ui.model.StoryCluster
import com.kshitiz.samachar24.ui.model.StoryClusterer

internal object BreakingNews {
    private const val MIN_SOURCES = 3

    /**
     * Picks the most widely covered story the user hasn't seen. [seen] are articles they opened or
     * were alerted to. Another report of the same story rules it out too, whichever outlet it's from.
     */
    fun select(clusters: List<StoryCluster>, seen: List<NewsItem>): StoryCluster? {
        val seenIds = seen.map { it.id }.toSet()
        return clusters
            .filter { it.totalSourceCount >= MIN_SOURCES }
            .filter { cluster -> cluster.allItems.none { it.id in seenIds } }
            .filterNot { StoryClusterer.coversAny(it, seen) }
            .maxByOrNull { it.totalSourceCount }
    }
}
