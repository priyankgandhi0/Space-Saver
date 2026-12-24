package com.app.spacesaver.data

import android.app.usage.StorageStatsManager
import android.content.Context
import android.os.storage.StorageManager
import com.app.spacesaver.data.model.StorageSummary
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Internal storage totals. Needs no permission. */
class StorageRepository(
    context: Context,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    private val stats = context.getSystemService(Context.STORAGE_STATS_SERVICE) as StorageStatsManager

    suspend fun summary(): StorageSummary = withContext(io) {
        StorageSummary(
            totalBytes = stats.getTotalBytes(StorageManager.UUID_DEFAULT),
            freeBytes = stats.getFreeBytes(StorageManager.UUID_DEFAULT),
        )
    }
}
