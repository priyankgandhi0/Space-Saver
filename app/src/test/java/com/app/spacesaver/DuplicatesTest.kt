package com.app.spacesaver

import com.app.spacesaver.data.model.MediaItem
import com.app.spacesaver.data.model.MediaType
import com.app.spacesaver.data.model.Selection
import com.app.spacesaver.data.model.allExtras
import com.app.spacesaver.data.model.canSelect
import com.app.spacesaver.data.model.findDuplicates
import com.app.spacesaver.data.model.key
import com.app.spacesaver.data.model.keepingOneCopy
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DuplicatesTest {
    private fun item(id: Long, size: Long, date: Long = id, type: MediaType = MediaType.Image) =
        MediaItem(id = id, name = "f$id", folder = "", dateModifiedSec = date, sizeBytes = size, type = type)

    /** Content of each file by id. Same string means same bytes. */
    private fun find(items: List<MediaItem>, content: Map<Long, String?>) = runBlocking {
        findDuplicates(items, { content[it.id] }, { content[it.id] })
    }

    @Test
    fun sameSizeButDifferentContentIsNotADuplicate() {
        val items = listOf(item(1, 100), item(2, 100))
        assertTrue(find(items, mapOf(1L to "a", 2L to "b")).isEmpty())
    }

    @Test
    fun sameContentIsGroupedAndOldestIsKept() {
        val items = listOf(item(1, 100, date = 50), item(2, 100, date = 10), item(3, 100, date = 30))
        val groups = find(items, mapOf(1L to "x", 2L to "x", 3L to "x"))
        assertEquals(1, groups.size)
        assertEquals(2L, groups[0].keeper.id)
        assertEquals(listOf(3L, 1L), groups[0].extras.map { it.id })
    }

    @Test
    fun differentSizesAreNeverCompared() {
        val items = listOf(item(1, 100), item(2, 200))
        assertTrue(find(items, mapOf(1L to "x", 2L to "x")).isEmpty())
    }

    @Test
    fun unreadableFilesAreNeverGrouped() {
        val items = listOf(item(1, 100), item(2, 100), item(3, 100))
        val groups = find(items, mapOf(1L to "x", 2L to null, 3L to null))
        assertTrue(groups.isEmpty())
    }

    @Test
    fun aPhotoAndAVideoOfTheSameSizeAreNotMixed() {
        val items = listOf(item(1, 100, type = MediaType.Image), item(1, 100, type = MediaType.Video))
        assertTrue(find(items, mapOf(1L to "x")).isEmpty())
    }

    @Test
    fun extrasNeverIncludeTheKeeper() {
        val items = listOf(item(1, 100), item(2, 100), item(3, 50), item(4, 50))
        val groups = find(items, mapOf(1L to "a", 2L to "a", 3L to "b", 4L to "b"))
        val extras = groups.allExtras().map { it.id }.toSet()
        assertEquals(setOf(2L, 4L), extras)
    }

    @Test
    fun cannotTickTheLastUntickedCopy() {
        val items = listOf(item(1, 100), item(2, 100), item(3, 100))
        val group = find(items, mapOf(1L to "x", 2L to "x", 3L to "x"))[0]
        var selection = Selection()
        // Ticking two of three is fine; the third would remove every copy.
        selection = selection.toggle(group.items[1].key).toggle(group.items[2].key)
        assertFalse(selection.canSelect(group, group.items[0].key))
        assertTrue(Selection().canSelect(group, group.items[0].key))
    }

    @Test
    fun ifEveryCopyIsTickedTheKeeperIsUnticked() {
        val items = listOf(item(1, 100), item(2, 100))
        val group = find(items, mapOf(1L to "x", 2L to "x"))
        val all = Selection(items.map { it.key }.toSet())
        val fixed = all.keepingOneCopy(group)
        assertEquals(1, fixed.keys.size)
        assertFalse(group[0].keeper.key in fixed.keys)
    }
}
