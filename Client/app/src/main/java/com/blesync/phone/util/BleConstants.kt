package com.blesync.phone.util

import java.util.UUID

/**
 * BLE Constants shared between phone and watch apps
 */
object BleConstants {
    /**
     * Custom BLE Service UUID for notification sync
     * Generated UUID: 00001234-0000-1000-8000-00805f9b34fb
     */
    val SERVICE_UUID: UUID = UUID.fromString("00001234-0000-1000-8000-00805f9b34fb")

    /**
     * Custom BLE Characteristic UUID for notification data
     * Generated UUID: 00005678-0000-1000-8000-00805f9b34fb
     * 
     * Properties: WRITE, READ (optional)
     * Phone writes notification JSON to this characteristic
     * Watch reads from this characteristic
     */
    val CHARACTERISTIC_UUID: UUID = UUID.fromString("00005678-0000-1000-8000-00805f9b34fb")

    /**
     * Device name pattern for filtering during BLE scan
     */
    const val WATCH_DEVICE_NAME = "BLE_Watch"

    /**
     * Maximum notification text length (bytes)
     */
    const val MAX_NOTIFICATION_TEXT_LENGTH = 200

    /**
     * Maximum BLE payload size (bytes)
     * BLE can handle up to 512 bytes with proper MTU negotiation
     */
    const val MAX_BLE_PAYLOAD_SIZE = 512

    /**
     * Scan timeout in milliseconds
     */
    const val SCAN_TIMEOUT_MS = 10_000L

    /**
     * Connection timeout in milliseconds
     */
    const val CONNECTION_TIMEOUT_MS = 10_000L

    /**
     * Reconnection delay in milliseconds
     */
    const val RECONNECTION_DELAY_MS = 5_000L

    /**
     * Maximum number of queued notifications
     */
    const val MAX_QUEUE_SIZE = 50
}
