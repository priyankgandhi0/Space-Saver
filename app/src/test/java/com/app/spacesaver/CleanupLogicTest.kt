package com.app.spacesaver

import com.app.spacesaver.data.model.MediaItem
import com.app.spacesaver.data.model.MediaKey
import com.app.spacesaver.data.model.MediaType
import com.app.spacesaver.data.model.Selection
import com.app.spacesaver.data.model.key
import com.app.spacesaver.data.model.reconcile
import com.app.spacesaver.data.model.totalBytes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Safety rules for deletion: nothing preselected, and only confirmed removals are reported. */
class CleanupLogicTest {

    private fun item(id: Long, bytes: Long, type: MediaType = MediaType.Video) = MediaItem(
        id = id, name = "f$id", folder = "", dateModifiedSec = 0L, sizeBytes = bytes, type = type,
    )

    private val items = listOf(item(1, 500), item(2, 300), item(3, 200))

    @Test
    fun selectionStartsEmpty() {
        val selection = Selection()
        assertTrue(selection.pick(items).isEmpty())
        assertFalse(selection.isSelected(items[0].key))
    }

    @Test
    fun toggleSelectsThenDeselects() {
        val once = Selection().toggle(items[1].key)
        assertEquals(listOf(items[1]), once.pick(items))
        assertTrue(once.toggle(items[1].key).pick(items).isEmpty())
    }

    @Test
    fun totalsCoverOnlySelectedItems() {
        val picked = Selection().toggle(items[0].key).toggle(items[2].key).pick(items)
        assertEquals(2, picked.size)
        assertEquals(700L, picked.totalBytes())
    }

    @Test
    fun staleKeysAreIgnored() {
        val selection = Selection().toggle(MediaKey(MediaType.Video, 99))
        assertTrue(selection.pick(items).isEmpty())
    }

    @Test
    fun sameIdInDifferentTypesIsNotTheSameFile() {
        val video = item(1, 100, MediaType.Video)
        val photo = item(1, 50, MediaType.Image)
        val picked = Selection().toggle(video.key).pick(listOf(video, photo))
        assertEquals(listOf(video), picked)
    }

    @Test
    fun selectAllThenWithoutClearsOnlyThoseKeys() {
        val all = Selection().with(items.map { it.key })
        assertEquals(3, all.pick(items).size)
        val rest = all.without(listOf(items[0].key))
        assertEquals(listOf(items[1], items[2]), rest.pick(items))
    }

    @Test
    fun removedMeansNoLongerListed() {
        val result = reconcile(items, stillPresent = emptySet(), usedTrash = true)
        assertEquals(3, result.removed.size)
        assertEquals(1000L, result.removedBytes)
        assertTrue(result.failed.isEmpty())
    }

    @Test
    fun filesStillListedAreReportedAsFailed() {
        val result = reconcile(items, stillPresent = setOf(items[1].key), usedTrash = true)
        assertEquals(listOf(items[0], items[2]), result.removed)
        assertEquals(listOf(items[1]), result.failed)
        assertEquals(700L, result.removedBytes)
    }

    @Test
    fun ifTheCheckFailedNothingIsClaimed() {
        // The caller passes every requested key as present when MediaStore could not be queried.
        val result = reconcile(items, stillPresent = items.map { it.key }.toSet(), usedTrash = true)
        assertTrue(result.removed.isEmpty())
        assertEquals(0L, result.removedBytes)
        assertEquals(3, result.failed.size)
    }

    @Test
    fun resultRemembersWhetherTrashWasUsed() {
        assertTrue(reconcile(items, emptySet(), usedTrash = true).usedTrash)
        assertFalse(reconcile(items, emptySet(), usedTrash = false).usedTrash)
    }
}
