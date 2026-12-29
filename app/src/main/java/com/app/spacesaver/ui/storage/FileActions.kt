package com.app.spacesaver.ui.storage

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.app.spacesaver.data.BrowserEntry
import java.io.File

/** Opening and sharing files with other apps. Each file is passed through the FileProvider with a read-only grant. */
object FileActions {
    private fun uriOf(context: Context, entry: BrowserEntry): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", File(entry.path))

    /** True when an app was started. False when no app can open the file (the caller says so). */
    fun open(context: Context, entry: BrowserEntry): Boolean {
        val uri = runCatching { uriOf(context, entry) }.getOrNull() ?: return false
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, entry.mimeType.ifEmpty { "*/*" })
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        return start(context, intent)
    }

    /** Files only; a folder in [entries] is ignored. Returns false when there was nothing to share or nothing took it. */
    fun share(context: Context, entries: List<BrowserEntry>): Boolean {
        val files = entries.filter { !it.isDirectory }
        if (files.isEmpty()) return false
        val uris = ArrayList(files.mapNotNull { runCatching { uriOf(context, it) }.getOrNull() })
        if (uris.isEmpty()) return false
        val mimes = files.map { it.mimeType.ifEmpty { "*/*" } }.distinct()
        val intent = if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uris.first())
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
        }
        intent.setType(if (mimes.size == 1) mimes.first() else "*/*").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        return start(context, Intent.createChooser(intent, null))
    }

    private fun start(context: Context, intent: Intent): Boolean = try {
        context.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }
}
