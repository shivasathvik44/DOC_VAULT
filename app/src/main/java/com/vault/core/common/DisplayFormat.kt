package com.vault.core.common

import java.util.Locale

fun formatBytes(bytes: Long?): String =
    when {
        bytes == null -> "Unavailable"
        bytes < 1024 -> "$bytes B"
        bytes < 1024 * 1024 -> String.format(Locale.ROOT, "%.1f KiB", bytes / 1024.0)
        bytes < 1024L * 1024 * 1024 ->
            String.format(Locale.ROOT, "%.1f MiB", bytes / (1024.0 * 1024))
        else -> String.format(Locale.ROOT, "%.2f GiB", bytes / (1024.0 * 1024 * 1024))
    }
