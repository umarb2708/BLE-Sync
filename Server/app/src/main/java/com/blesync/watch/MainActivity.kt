package com.blesync.watch

import android.content.Context
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.util.Log
import android.view.View
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.blesync.watch.ble.BleServerManager
import com.blesync.watch.model.NotificationPayload
import com.blesync.watch.repository.NotificationStore
import com.blesync.watch.util.BleConstants
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Main activity for the watch app
 * Handles BLE server, notification display, and UI updates
 */
class MainActivity : AppCompatActivity() {

    private lateinit var bleServerManager: BleServerManager
    private lateinit var notificationStore: NotificationStore
    private lateinit var notificationAdapter: NotificationAdapter
    private lateinit var vibrator: Vibrator
    
    // UI elements
    private lateinit var statusText: TextView
    private lateinit var statusIndicator: View
    private lateinit var notificationCount: TextView
    private lateinit var btnStartServer: Button
    private lateinit var btnClearNotifications: Button
    private lateinit var notificationsList: RecyclerView
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        
        initializeViews()
        
        bleServerManager = BleServerManager(this)
        notificationStore = NotificationStore()
        vibrator = getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        
        setupRecyclerView()
        setupBleCallbacks()
        setupClickListeners()
        observeNotifications()
        observeServerState()
        
        // Set device name
        bleServerManager.setDeviceName(BleConstants.WATCH_DEVICE_NAME)
        
        // Check BLE support
        if (!bleServerManager.isBleSupported()) {
            showError(getString(R.string.error_ble_not_supported))
            return
        }
        
        // Auto-start server
        startServer()
    }
    
    override fun onDestroy() {
        super.onDestroy()
        bleServerManager.stopServer()
    }
    
    /**
     * Initialize UI views
     */
    private fun initializeViews() {
        statusText = findViewById(R.id.statusText)
        statusIndicator = findViewById(R.id.statusIndicator)
        notificationCount = findViewById(R.id.notificationCount)
        btnStartServer = findViewById(R.id.btnStartServer)
        btnClearNotifications = findViewById(R.id.btnClearNotifications)
        notificationsList = findViewById(R.id.notificationsList)
    }
    
    /**
     * Setup RecyclerView
     */
    private fun setupRecyclerView() {
        notificationAdapter = NotificationAdapter()
        notificationsList.apply {
            layoutManager = LinearLayoutManager(this@MainActivity)
            adapter = notificationAdapter
        }
    }
    
    /**
     * Setup click listeners
     */
    private fun setupClickListeners() {
        btnStartServer.setOnClickListener {
            if (bleServerManager.serverState.value == BleServerManager.ServerState.STOPPED) {
                startServer()
            } else {
                stopServer()
            }
        }
        
        btnClearNotifications.setOnClickListener {
            clearNotifications()
        }
    }
    
    /**
     * Start BLE server
     */
    private fun startServer() {
        if (!bleServerManager.isBluetoothEnabled()) {
            showError(getString(R.string.error_bluetooth_disabled))
            return
        }
        
        val success = bleServerManager.startServer()
        if (!success) {
            showError(getString(R.string.error_server_start_failed))
        }
    }
    
    /**
     * Stop BLE server
     */
    private fun stopServer() {
        bleServerManager.stopServer()
    }
    
    /**
     * Clear all notifications
     */
    private fun clearNotifications() {
        notificationStore.clear()
        Log.d(TAG, "Notifications cleared")
    }
    
    /**
     * Setup BLE callbacks
     */
    private fun setupBleCallbacks() {
        bleServerManager.onNotificationReceived = { notification ->
            runOnUiThread {
                handleNotificationReceived(notification)
            }
        }
        
        bleServerManager.onServerStateChanged = { state ->
            runOnUiThread {
                updateServerStatus(state)
            }
        }
    }
    
    /**
     * Handle notification received from phone
     */
    private fun handleNotificationReceived(notification: NotificationPayload) {
        // Add to store
        notificationStore.add(notification)
        
        // Vibrate
        vibrateNotification()
        
        Log.d(TAG, "Notification received and stored: ${notification.app} - ${notification.title}")
    }
    
    /**
     * Vibrate on notification received
     */
    private fun vibrateNotification() {
        try {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                vibrator.vibrate(
                    VibrationEffect.createOneShot(200, VibrationEffect.DEFAULT_AMPLITUDE)
                )
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(200)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error vibrating", e)
        }
    }
    
    /**
     * Observe notifications from store
     */
    private fun observeNotifications() {
        lifecycleScope.launch {
            notificationStore.notificationsFlow.collectLatest { notifications ->
                notificationAdapter.submitList(notifications)
            }
        }
        
        lifecycleScope.launch {
            notificationStore.countFlow.collectLatest { count ->
                updateNotificationCount(count)
            }
        }
    }
    
    /**
     * Observe server state
     */
    private fun observeServerState() {
        lifecycleScope.launch {
            bleServerManager.serverState.collectLatest { state ->
                updateServerStatus(state)
            }
        }
    }
    
    /**
     * Update server status UI
     */
    private fun updateServerStatus(state: BleServerManager.ServerState) {
        when (state) {
            BleServerManager.ServerState.STOPPED -> {
                statusText.text = getString(R.string.status_stopped)
                statusIndicator.setBackgroundColor(resources.getColor(android.R.color.holo_red_dark))
                btnStartServer.text = getString(R.string.btn_start_server)
                Log.d(TAG, "Server status: Stopped")
            }
            
            BleServerManager.ServerState.ADVERTISING -> {
                statusText.text = getString(R.string.status_advertising)
                statusIndicator.setBackgroundColor(resources.getColor(android.R.color.holo_orange_dark))
                btnStartServer.text = getString(R.string.btn_stop_server)
                Log.d(TAG, "Server status: Advertising")
            }
            
            BleServerManager.ServerState.CONNECTED -> {
                statusText.text = getString(R.string.status_connected)
                statusIndicator.setBackgroundColor(resources.getColor(android.R.color.holo_green_dark))
                btnStartServer.text = getString(R.string.btn_stop_server)
                Log.d(TAG, "Server status: Connected")
            }
        }
    }
    
    /**
     * Update notification count UI
     */
    private fun updateNotificationCount(count: Int) {
        notificationCount.text = if (count == 0) {
            getString(R.string.no_notifications)
        } else {
            getString(R.string.notifications_count, count)
        }
    }
    
    /**
     * Show error dialog
     */
    private fun showError(message: String) {
        AlertDialog.Builder(this)
            .setTitle("Error")
            .setMessage(message)
            .setPositiveButton("OK", null)
            .show()
        
        Log.e(TAG, "ERROR: $message")
    }
    
    companion object {
        private const val TAG = "MainActivity"
    }
}
