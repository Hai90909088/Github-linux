package com.example.ui.components

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object TimeFormatters {
    private val dateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM HH:mm", Locale("vi", "VN"))
        .withZone(ZoneId.systemDefault())

    fun formatCountdown(totalSeconds: Long): String {
        val clamped = totalSeconds.coerceAtLeast(0L)
        val hours = clamped / 3600L
        val minutes = (clamped % 3600L) / 60L
        val seconds = clamped % 60L
        return String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
    }

    fun formatTimestamp(epochSeconds: Long): String {
        return runCatching {
            dateTimeFormatter.format(Instant.ofEpochSecond(epochSeconds))
        }.getOrDefault("--/-- --:--")
    }

    fun formatDuration(startEpochSec: Long, endEpochSec: Long): String {
        val diff = (endEpochSec - startEpochSec).coerceAtLeast(0L)
        val hours = diff / 3600L
        val minutes = (diff % 3600L) / 60L
        val seconds = diff % 60L
        return when {
            hours > 0 -> "${hours}g ${minutes}p"
            minutes > 0 -> "${minutes}p ${seconds}s"
            else -> "${seconds}s"
        }
    }
}
