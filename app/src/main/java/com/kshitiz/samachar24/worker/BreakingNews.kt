package com.kshitiz.samachar24.worker

import com.kshitiz.samachar24.ui.model.StoryCluster

internal object BreakingNews {
    private const val MIN_SOURCES = 3

    /**
     * Picks the most widely covered story the user hasn't been alerted to. Any already-notified
     * article rules a story out, so a changed lead article doesn't trigger a second alert.
     */
    fun select(clusters: List<StoryCluster>, notifiedIds: Set<String>): StoryCluster? =
        clusters
            .filter { it.totalSourceCount >= MIN_SOURCES }
            .filter { cluster -> cluster.allItems.none { it.id in notifiedIds } }
            .maxByOrNull { it.totalSourceCount }
}
