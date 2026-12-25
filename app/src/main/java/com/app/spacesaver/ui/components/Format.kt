package com.app.spacesaver.ui.components

import android.content.Context
import android.text.format.Formatter

/** File size for display. Android writes "kB"; the app shows "KB" everywhere. */
fun formatSize(context: Context, bytes: Long): String =
    Formatter.formatShortFileSize(context, bytes).replace("kB", "KB")
