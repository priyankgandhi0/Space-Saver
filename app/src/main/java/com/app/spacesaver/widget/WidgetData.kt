package com.app.spacesaver.widget

import android.app.ActivityManager
import android.content.Context
import android.os.Environment
import androidx.core.content.edit
import com.app.spacesaver.data.AppsRepository
import com.app.spacesaver.data.DocumentRepository
import com.app.spacesaver.data.JunkScanner
import com.app.spacesaver.data.MediaRepository
import com.app.spacesaver.data.StorageRepository
import com.app.spacesaver.data.model.MediaType
import com.app.spacesaver.data.model.StorageSummary
import com.app.spacesaver.data.permissions.AccessChecker
import com.app.spacesaver.data.permissions.JunkAccess
import com.app.spacesaver.data.permissions.MediaAccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Sizes by type. Null means "not measured" (no access), never zero. */
data class CategoryBytes(
    val apps: Long? = null,
    val videos: Long? = null,
    val photos: Long? = null,
    val audio: Long? = null,
    val documents: Long? = null,
)

data class JunkSnapshot(val bytes: Long, val checkedAtMs: Long)

data class WidgetData(
    val storage: StorageSummary,
    val categories: CategoryBytes,
    val junk: JunkSnapshot?,
    val ramTotal: Long,
    val ramUsed: Long,
)

/** The last real junk scan, kept so a widget can show it without scanning on every redraw. */
object JunkCache {
    private fun prefs(context: Context) = context.getSharedPreferences("widgets", Context.MODE_PRIVATE)

    fun read(context: Context): JunkSnapshot? {
        val p = prefs(context)
        val at = p.getLong("junk_at", 0L)
        return if (at == 0L) null else JunkSnapshot(p.getLong("junk_bytes", 0L), at)
    }

    fun save(context: Context, bytes: Long) {
        prefs(context).edit {
            putLong("junk_bytes", bytes)
            putLong("junk_at", System.currentTimeMillis())
        }
    }

    suspend fun scan(context: Context) = withContext(Dispatchers.IO) {
        val roots = if (JunkAccess.granted(context)) listOf(Environment.getExternalStorageDirectory()) else emptyList()
        val scan = JunkScanner(roots, listOfNotNull(context.cacheDir, context.externalCacheDir)).scan()
        save(context, scan.totalBytes)
    }
}

/** Reads everything the widgets show. A category that cannot be read is left out. */
suspend fun loadWidgetData(context: Context): WidgetData = withContext(Dispatchers.IO) {
    suspend fun <T> attempt(block: suspend () -> T?): T? = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    val access = AccessChecker(context)
    val canReadMedia = listOf(MediaType.Image, MediaType.Video, MediaType.Audio)
        .any { access.mediaAccess(it) != MediaAccess.None }
    val media = if (canReadMedia) attempt { MediaRepository(context).totals() } else null
    val documents = DocumentRepository(context)
    val categories = CategoryBytes(
        apps = if (!access.hasUsageAccess()) null else attempt {
            AppsRepository(context).apps().mapNotNull { it.appBytes }.takeIf { it.isNotEmpty() }?.sum()
        },
        videos = media?.videosBytes,
        photos = media?.photosBytes,
        audio = media?.audioBytes,
        documents = if (!documents.hasAccess()) null else attempt { documents.totalBytes() },
    )
    val memory = ActivityManager.MemoryInfo()
    context.getSystemService(ActivityManager::class.java).getMemoryInfo(memory)
    WidgetData(
        storage = StorageRepository(context).summary(),
        categories = categories,
        junk = JunkCache.read(context),
        ramTotal = memory.totalMem,
        ramUsed = (memory.totalMem - memory.availMem).coerceAtLeast(0L),
    )
}
