package com.blesync.phone.model

import com.google.gson.Gson
import com.blesync.phone.util.BleConstants

/**
 * Data class representing a notification to be synced to the watch
 * 
 * @property id Unique identifier for the notification
 * @property pkg Package name of the app that posted the notification
 * @property app Display name of the app
 * @property title Notification title
 * @property text Notification body text
 * @property timestamp Unix timestamp in milliseconds when notification was posted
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
         * Serialize notification to JSON string
         */
        fun toJson(notification: NotificationPayload): String {
            return gson.toJson(notification)
        }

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
         * Truncate text if it exceeds max length
         */
        fun String.truncate(maxLength: Int = BleConstants.MAX_NOTIFICATION_TEXT_LENGTH): String {
            return if (this.length > maxLength) {
                this.substring(0, maxLength - 3) + "..."
            } else {
                this
            }
        }
    }

    /**
     * Convert to JSON bytes for BLE transmission
     */
    fun toBytes(): ByteArray {
        return toJson(this).toByteArray(Charsets.UTF_8)
    }

    /**
     * Get display format for UI
     */
    fun getDisplayString(): String {
        return "$app: $title - ${text.take(50)}${if (text.length > 50) "..." else ""}"
    }
}
