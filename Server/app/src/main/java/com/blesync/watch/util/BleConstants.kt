package com.blesync.watch.util

import java.util.UUID

/**
 * BLE Constants shared between phone and watch apps
 * MUST match exactly with phone app constants
 */
object BleConstants {
    /**
     * Custom BLE Service UUID for notification sync
     */
    val SERVICE_UUID: UUID = UUID.fromString("00001234-0000-1000-8000-00805f9b34fb")

    /**
     * Custom BLE Characteristic UUID for notification data
     */
    val CHARACTERISTIC_UUID: UUID = UUID.fromString("00005678-0000-1000-8000-00805f9b34fb")

    /**
     * Device name for BLE advertising
     */
    const val WATCH_DEVICE_NAME = "BLE_Watch"

    /**
     * Maximum notification text length (bytes)
     */
    const val MAX_NOTIFICATION_TEXT_LENGTH = 200

    /**
     * Maximum number of stored notifications
     */
    const val MAX_STORED_NOTIFICATIONS = 20
}
