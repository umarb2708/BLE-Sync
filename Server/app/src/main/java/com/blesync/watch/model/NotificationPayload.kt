package com.blesync.watch.model

import com.google.gson.Gson

/**
 * Data class representing a notification received from phone
 * MUST match exactly with phone app data class
 */
data class NotificationPayload(
    val id: String,
    val pkg: String,
    val app: String,
    val title: String,
    val text: String,
    val timestamp: Long
) {
    companion object {
        private val gson = Gson()

        /**
         * Deserialize JSON string to notification
         */
        fun fromJson(json: String): NotificationPayload? {
            return try {
                gson.fromJson(json, NotificationPayload::class.java)
            } catch (e: Exception) {
                null
            }
        }

        /**
         * Deserialize JSON bytes to notification
         */
        fun fromBytes(bytes: ByteArray): NotificationPayload? {
            return try {
                val json = String(bytes, Charsets.UTF_8)
                fromJson(json)
            } catch (e: Exception) {
                null
            }
        }
    }

    /**
     * Get relative time string
     */
    fun getRelativeTime(): String {
        val now = System.currentTimeMillis()
        val diff = now - timestamp

        return when {
            diff < 60_000 -> "Just now"
            diff < 3600_000 -> "${diff / 60_000}m ago"
            diff < 86400_000 -> "${diff / 3600_000}h ago"
            else -> "${diff / 86400_000}d ago"
        }
    }
}
