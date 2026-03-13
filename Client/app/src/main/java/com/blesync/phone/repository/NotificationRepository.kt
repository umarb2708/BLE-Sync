package com.blesync.phone.repository

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.blesync.phone.model.NotificationPayload
import com.blesync.phone.util.BleConstants
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.LinkedList

/**
 * Repository for managing notification queue
 * Handles queueing notifications when watch is disconnected
 */
class NotificationRepository(context: Context) {
    
    private val prefs: SharedPreferences = context.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )
    
    private val gson = Gson()
    
    // In-memory queue
    private val notificationQueue = LinkedList<NotificationPayload>()
    
    // Flow for observing queue size
    private val _queueSize = MutableStateFlow(0)
    val queueSize: StateFlow<Int> = _queueSize.asStateFlow()
    
    init {
        loadQueueFromPrefs()
    }
    
    /**
     * Add notification to queue
     */
    fun enqueue(notification: NotificationPayload) {
        synchronized(notificationQueue) {
            // Remove oldest if queue is full
            if (notificationQueue.size >= BleConstants.MAX_QUEUE_SIZE) {
                notificationQueue.removeFirst()
                Log.w(TAG, "Queue full, removed oldest notification")
            }
            
            notificationQueue.add(notification)
            _queueSize.value = notificationQueue.size
            
            saveQueueToPrefs()
            
            Log.d(TAG, "Enqueued notification: ${notification.getDisplayString()}, Queue size: ${notificationQueue.size}")
        }
    }
    
    /**
     * Get next notification from queue without removing
     */
    fun peek(): NotificationPayload? {
        synchronized(notificationQueue) {
            return notificationQueue.firstOrNull()
        }
    }
    
    /**
     * Remove notification from queue after successful send
     */
    fun dequeue(): NotificationPayload? {
        synchronized(notificationQueue) {
            val notification = notificationQueue.poll()
            _queueSize.value = notificationQueue.size
            
            saveQueueToPrefs()
            
            if (notification != null) {
                Log.d(TAG, "Dequeued notification: ${notification.getDisplayString()}, Remaining: ${notificationQueue.size}")
            }
            
            return notification
        }
    }
    
    /**
     * Get all queued notifications
     */
    fun getAll(): List<NotificationPayload> {
        synchronized(notificationQueue) {
            return notificationQueue.toList()
        }
    }
    
    /**
     * Clear all queued notifications
     */
    fun clear() {
        synchronized(notificationQueue) {
            notificationQueue.clear()
            _queueSize.value = 0
            
            saveQueueToPrefs()
            
            Log.d(TAG, "Cleared notification queue")
        }
    }
    
    /**
     * Get queue size
     */
    fun size(): Int {
        synchronized(notificationQueue) {
            return notificationQueue.size
        }
    }
    
    /**
     * Check if queue is empty
     */
    fun isEmpty(): Boolean {
        synchronized(notificationQueue) {
            return notificationQueue.isEmpty()
        }
    }
    
    /**
     * Save queue to SharedPreferences for persistence
     */
    private fun saveQueueToPrefs() {
        try {
            val json = gson.toJson(notificationQueue.toList())
            prefs.edit().putString(KEY_QUEUE, json).apply()
        } catch (e: Exception) {
            Log.e(TAG, "Error saving queue to prefs", e)
        }
    }
    
    /**
     * Load queue from SharedPreferences
     */
    private fun loadQueueFromPrefs() {
        try {
            val json = prefs.getString(KEY_QUEUE, null)
            if (json != null) {
                val type = object : TypeToken<List<NotificationPayload>>() {}.type
                val list: List<NotificationPayload> = gson.fromJson(json, type)
                
                synchronized(notificationQueue) {
                    notificationQueue.clear()
                    notificationQueue.addAll(list)
                    _queueSize.value = notificationQueue.size
                }
                
                Log.d(TAG, "Loaded ${notificationQueue.size} notifications from prefs")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error loading queue from prefs", e)
        }
    }
    
    companion object {
        private const val TAG = "NotificationRepository"
        private const val PREFS_NAME = "notification_queue"
        private const val KEY_QUEUE = "queue"
    }
}
