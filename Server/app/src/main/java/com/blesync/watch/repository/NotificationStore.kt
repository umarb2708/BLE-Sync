package com.blesync.watch.repository

import android.util.Log
import com.blesync.watch.model.NotificationPayload
import com.blesync.watch.util.BleConstants
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.LinkedList

/**
 * In-memory storage for received notifications
 */
class NotificationStore {
    
    // Store notifications in a linked list (FIFO)
    private val notifications = LinkedList<NotificationPayload>()
    
    // Flow for observing notification list
    private val _notificationsFlow = MutableStateFlow<List<NotificationPayload>>(emptyList())
    val notificationsFlow: StateFlow<List<NotificationPayload>> = _notificationsFlow.asStateFlow()
    
    // Flow for notification count
    private val _countFlow = MutableStateFlow(0)
    val countFlow: StateFlow<Int> = _countFlow.asStateFlow()
    
    /**
     * Add a notification to the store
     */
    @Synchronized
    fun add(notification: NotificationPayload) {
        // Check if already exists (avoid duplicates)
        val existing = notifications.find { it.id == notification.id }
        if (existing != null) {
            Log.d(TAG, "Notification already exists: ${notification.id}")
            return
        }
        
        // Remove oldest if at capacity
        if (notifications.size >= BleConstants.MAX_STORED_NOTIFICATIONS) {
            val removed = notifications.removeFirst()
            Log.d(TAG, "Removed oldest notification: ${removed.id}")
        }
        
        // Add new notification (most recent at the end)
        notifications.add(notification)
        
        // Update flows
        updateFlows()
        
        Log.d(TAG, "Added notification: ${notification.app} - ${notification.title}, Total: ${notifications.size}")
    }
    
    /**
     * Get all notifications (newest first for display)
     */
    @Synchronized
    fun getAll(): List<NotificationPayload> {
        return notifications.reversed() // Reverse to show newest first
    }
    
    /**
     * Get notification count
     */
    @Synchronized
    fun getCount(): Int {
        return notifications.size
    }
    
    /**
     * Clear all notifications
     */
    @Synchronized
    fun clear() {
        notifications.clear()
        updateFlows()
        Log.d(TAG, "Cleared all notifications")
    }
    
    /**
     * Get latest notification
     */
    @Synchronized
    fun getLatest(): NotificationPayload? {
        return notifications.lastOrNull()
    }
    
    /**
     * Update flows with current data
     */
    private fun updateFlows() {
        _notificationsFlow.value = getAll()
        _countFlow.value = notifications.size
    }
    
    companion object {
        private const val TAG = "NotificationStore"
    }
}
