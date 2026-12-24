package com.app.spacesaver.data

import android.Manifest
import com.app.spacesaver.data.model.MediaType
import com.app.spacesaver.data.model.StorageSummary
import com.app.spacesaver.data.permissions.MediaAccess
import com.app.spacesaver.data.permissions.MediaPermissionRules
import org.junit.Assert.assertEquals
import org.junit.Test

class MediaPermissionRulesTest {

    private fun granted(vararg p: String): (String) -> Boolean = { it in p }

    @Test
    fun android12AndBelow_usesReadExternalStorage() {
        assertEquals(
            listOf(Manifest.permission.READ_EXTERNAL_STORAGE),
            MediaPermissionRules.permissionsToRequest(31, setOf(MediaType.Image)),
        )
        assertEquals(
            MediaAccess.Full,
            MediaPermissionRules.accessFor(31, MediaType.Video, granted(Manifest.permission.READ_EXTERNAL_STORAGE)),
        )
        assertEquals(MediaAccess.None, MediaPermissionRules.accessFor(31, MediaType.Video, granted()))
    }

    @Test
    fun android13_requestsOnlyNeededMediaPermissions() {
        assertEquals(
            listOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO),
            MediaPermissionRules.permissionsToRequest(33, setOf(MediaType.Image, MediaType.Video)),
        )
        assertEquals(
            listOf(Manifest.permission.READ_MEDIA_AUDIO),
            MediaPermissionRules.permissionsToRequest(33, setOf(MediaType.Audio)),
        )
    }

    @Test
    fun android14_addsVisualUserSelectedForPhotosAndVideo() {
        val result = MediaPermissionRules.permissionsToRequest(34, setOf(MediaType.Image))
        assertEquals(
            listOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED),
            result,
        )
    }

    @Test
    fun android14_partialAccessIsReportedAsPartial() {
        val onlySelected = granted(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
        assertEquals(MediaAccess.Partial, MediaPermissionRules.accessFor(34, MediaType.Image, onlySelected))
        assertEquals(MediaAccess.Partial, MediaPermissionRules.accessFor(34, MediaType.Video, onlySelected))
        // Audio has no partial mode.
        assertEquals(MediaAccess.None, MediaPermissionRules.accessFor(34, MediaType.Audio, onlySelected))
    }

    @Test
    fun fullAccessWinsOverPartial() {
        val both = granted(
            Manifest.permission.READ_MEDIA_IMAGES,
            Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
        )
        assertEquals(MediaAccess.Full, MediaPermissionRules.accessFor(34, MediaType.Image, both))
    }

    @Test
    fun visualUserSelectedIgnoredBeforeAndroid14() {
        val p = granted(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
        assertEquals(MediaAccess.None, MediaPermissionRules.accessFor(33, MediaType.Image, p))
    }

    @Test
    fun storageSummary_neverNegativeAndFractionClamped() {
        assertEquals(0L, StorageSummary(totalBytes = 100, freeBytes = 150).usedBytes)
        assertEquals(0f, StorageSummary(totalBytes = 0, freeBytes = 0).usedFraction, 0f)
        assertEquals(0.75f, StorageSummary(totalBytes = 100, freeBytes = 25).usedFraction, 0.0001f)
    }
}
