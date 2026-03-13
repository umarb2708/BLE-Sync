package com.blesync.phone

import android.app.Notification
import android.content.Intent
import android.os.IBinder
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.blesync.phone.ble.BleClientManager
import com.blesync.phone.model.NotificationPayload
import com.blesync.phone.model.NotificationPayload.Companion.truncate
import com.blesync.phone.repository.NotificationRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * NotificationListenerService implementation that captures system notifications
 * and sends them to the watch via BLE
 */
class NotificationCaptureService : NotificationListenerService() {

    private lateinit var bleClientManager: BleClientManager
    private lateinit var notificationRepository: NotificationRepository
    
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    
    // Track sent notifications to avoid duplicates
    private val sentNotificationIds = mutableSetOf<String>()
    
    // Packages to ignore (system/noisy apps)
    private val ignoredPackages = setOf(
        "android",
        "com.android.systemui",
        "com.android.providers.downloads",
        "com.blesync.phone"  // Ignore our own app
    )
    
    override fun onCreate() {
        super.onCreate()
        Log.d(TAG, "NotificationCaptureService created")
        
        bleClientManager = BleClientManager(this)
        notificationRepository = NotificationRepository(this)
        
        setupBleCallbacks()
        observeConnectionState()
    }
    
    override fun onDestroy() {
        super.onDestroy()
        Log.d(TAG, "NotificationCaptureService destroyed")
        
        bleClientManager.cleanup()
        serviceScope.cancel()
    }
    
    override fun onBind(intent: Intent?): IBinder? {
        Log.d(TAG, "Service bound")
        return super.onBind(intent)
    }
    
    override fun onNotificationPosted(sbn: StatusBarNotification) {
        try {
            // Extract notification data
            val packageName = sbn.packageName
            val notification = sbn.notification
            
            // Ignore certain packages
            if (ignoredPackages.contains(packageName)) {
                Log.d(TAG, "Ignoring notification from $packageName")
                return
            }
            
            // Ignore silent/low priority notifications
            if (notification.priority < Notification.PRIORITY_DEFAULT) {
                Log.d(TAG, "Ignoring low priority notification from $packageName")
                return
            }
            
            // Extract notification content
            val extras = notification.extras
            val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: ""
            val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString() ?: ""
            
            // Ignore empty notifications
            if (title.isEmpty() && text.isEmpty()) {
                Log.d(TAG, "Ignoring empty notification from $packageName")
                return
            }
            
            // Get app name
            val appName = try {
                val appInfo = packageManager.getApplicationInfo(packageName, 0)
                packageManager.getApplicationLabel(appInfo).toString()
            } catch (e: Exception) {
                packageName
            }
            
            // Create notification payload
            val notificationId = sbn.key ?: UUID.randomUUID().toString()
            val payload = NotificationPayload(
                id = notificationId,
                pkg = packageName,
                app = appName,
                title = title.truncate(),
                text = text.truncate(),
                timestamp = sbn.postTime
            )
            
            Log.d(TAG, "Captured notification: ${payload.getDisplayString()}")
            
            // Send or queue notification
            handleNotification(payload)
            
        } catch (e: Exception) {
            Log.e(TAG, "Error processing notification", e)
        }
    }
    
    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        // Optional: handle notification removal
        Log.d(TAG, "Notification removed: ${sbn.packageName}")
    }
    
    /**
     * Handle notification - send immediately if connected, otherwise queue
     */
    private fun handleNotification(payload: NotificationPayload) {
        // Check if already sent (avoid duplicates)
        if (sentNotificationIds.contains(payload.id)) {
            Log.d(TAG, "Notification already sent: ${payload.id}")
            return
        }
        
        when (bleClientManager.connectionState.value) {
            BleClientManager.ConnectionState.CONNECTED -> {
                // Send immediately
                bleClientManager.sendNotification(payload)
                sentNotificationIds.add(payload.id)
                
                // Broadcast to MainActivity for UI update
                broadcastNotificationSent(payload)
            }
            
            else -> {
                // Queue for later
                notificationRepository.enqueue(payload)
                Log.d(TAG, "Queued notification (not connected): ${payload.getDisplayString()}")
            }
        }
    }
    
    /**
     * Setup BLE callbacks
     */
    private fun setupBleCallbacks() {
        bleClientManager.onNotificationSent = { success, error ->
            if (success) {
                Log.d(TAG, "Notification sent successfully")
            } else {
                Log.e(TAG, "Failed to send notification: $error")
            }
        }
    }
    
    /**
     * Observe connection state and send queued notifications when connected
     */
    private fun observeConnectionState() {
        serviceScope.launch {
            bleClientManager.connectionState.collectLatest { state ->
                Log.d(TAG, "Connection state changed: $state")
                
                if (state == BleClientManager.ConnectionState.CONNECTED) {
                    // Send queued notifications
                    sendQueuedNotifications()
                }
            }
        }
    }
    
    /**
     * Send all queued notifications
     */
    private fun sendQueuedNotifications() {
        serviceScope.launch(Dispatchers.IO) {
            Log.d(TAG, "Sending queued notifications, queue size: ${notificationRepository.size()}")
            
            while (!notificationRepository.isEmpty()) {
                val notification = notificationRepository.peek()
                
                if (notification != null) {
                    // Send notification
                    bleClientManager.sendNotification(notification)
                    
                    // Remove from queue
                    notificationRepository.dequeue()
                    sentNotificationIds.add(notification.id)
                    
                    // Broadcast to MainActivity
                    broadcastNotificationSent(notification)
                    
                    // Throttle to avoid overwhelming BLE stack
                    kotlinx.coroutines.delay(1000)
                } else {
                    break
                }
            }
            
            Log.d(TAG, "Finished sending queued notifications")
        }
    }
    
    /**
     * Broadcast notification sent event to MainActivity
     */
    private fun broadcastNotificationSent(payload: NotificationPayload) {
        val intent = Intent(ACTION_NOTIFICATION_SENT)
        intent.putExtra(EXTRA_NOTIFICATION_APP, payload.app)
        intent.putExtra(EXTRA_NOTIFICATION_TITLE, payload.title)
        intent.putExtra(EXTRA_NOTIFICATION_TEXT, payload.text)
        intent.putExtra(EXTRA_NOTIFICATION_TIMESTAMP, payload.timestamp)
        sendBroadcast(intent)
    }
    
    companion object {
        private const val TAG = "NotificationCapture"
        
        const val ACTION_NOTIFICATION_SENT = "com.blesync.phone.NOTIFICATION_SENT"
        const val EXTRA_NOTIFICATION_APP = "app"
        const val EXTRA_NOTIFICATION_TITLE = "title"
        const val EXTRA_NOTIFICATION_TEXT = "text"
        const val EXTRA_NOTIFICATION_TIMESTAMP = "timestamp"
    }
}
