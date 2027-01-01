package com.kshitiz.samachar24.ui.model

/** Chooses the few big stories whose picture fills the width of the list. */
object WideStories {
    private const val MIN_SOURCES = 3

    /** At most one wide story in six keeps the list quick to scan. */
    private const val STORIES_BETWEEN = 5

    fun isCandidate(index: Int, cluster: StoryCluster): Boolean =
        cluster.lead.picture != null && (index == 0 || cluster.totalSourceCount >= MIN_SOURCES)

    fun mark(clusters: List<StoryCluster>, widePictures: Set<String>): List<StoryCluster> {
        var nextAllowed = 0
        return clusters.mapIndexed { index, cluster ->
            if (index >= nextAllowed && isCandidate(index, cluster) && cluster.lead.picture in widePictures) {
                nextAllowed = index + STORIES_BETWEEN + 1
                cluster.copy(isWide = true)
            } else {
                cluster
            }
        }
    }
}
