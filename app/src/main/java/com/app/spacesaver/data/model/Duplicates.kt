package com.app.spacesaver.data.model

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/**
 * Files with exactly the same content. [items] are ordered oldest first, so [keeper] (the first) is the
 * original and the rest are [extras]. Always has at least two items.
 */
data class DuplicateGroup(val items: List<MediaItem>) {
    val keeper: MediaItem get() = items.first()
    val extras: List<MediaItem> get() = items.drop(1)

    /** Space freed if every extra is removed. */
    val extraBytes: Long get() = extras.totalBytes()
}

/**
 * Finds files with identical content. Same size is only a hint: files are grouped by a hash of the first
 * bytes ([quickHash]) and then of the whole file ([fullHash]). A file that cannot be read (hash is null) is
 * never put in a group, so it can never be offered for deletion. Calls [onProgress] with files hashed so far
 * and the total to hash.
 */
suspend fun findDuplicates(
    items: List<MediaItem>,
    quickHash: suspend (MediaItem) -> String?,
    fullHash: suspend (MediaItem) -> String?,
    onProgress: (done: Int, total: Int) -> Unit = { _, _ -> },
): List<DuplicateGroup> {
    val sameSize = items.filter { it.sizeBytes > 0L }
        .groupBy { it.type to it.sizeBytes }
        .values.filter { it.size > 1 }
    val total = sameSize.sumOf { it.size }
    var done = 0
    val groups = mutableListOf<DuplicateGroup>()
    for (bucket in sameSize) {
        currentCoroutineContext().ensureActive()
        val byQuick = bucket.groupByHash(quickHash) { done++; onProgress(done, total) }
        for (candidates in byQuick) {
            val byFull = candidates.groupByHash(fullHash) { }
            byFull.forEach { same ->
                if (same.size > 1) {
                    groups += DuplicateGroup(same.sortedWith(compareBy({ it.dateModifiedSec }, { it.id })))
                }
            }
        }
    }
    return groups.sortedByDescending { it.extraBytes }
}

/** Buckets with more than one file, keyed by hash. Unreadable files (null hash) are left out. */
private suspend fun List<MediaItem>.groupByHash(
    hash: suspend (MediaItem) -> String?,
    onEach: () -> Unit,
): List<List<MediaItem>> {
    val map = LinkedHashMap<String, MutableList<MediaItem>>()
    for (item in this) {
        currentCoroutineContext().ensureActive()
        val h = hash(item)
        onEach()
        if (h != null) map.getOrPut(h) { mutableListOf() } += item
    }
    return map.values.filter { it.size > 1 }
}

/** The extra copies of every group: what is preselected. The keepers are never included. */
fun List<DuplicateGroup>.allExtras(): List<MediaItem> = flatMap { it.extras }

/**
 * True if ticking [key] still leaves at least one copy of [group] unticked.
 * This is the rule that makes it impossible to remove every copy of a file.
 */
fun Selection.canSelect(group: DuplicateGroup, key: MediaKey): Boolean =
    group.items.any { it.key != key && it.key !in keys }

/** Selection with the groups' invariant restored: if every copy of a group is ticked, the keeper is unticked. */
fun Selection.keepingOneCopy(groups: List<DuplicateGroup>): Selection {
    var result = keys
    for (group in groups) {
        if (group.items.all { it.key in result }) result = result - group.keeper.key
    }
    return Selection(result)
}
