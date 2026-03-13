package com.blesync.phone

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import android.view.View
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.blesync.phone.ble.BleClientManager
import com.blesync.phone.model.NotificationPayload
import com.blesync.phone.repository.NotificationRepository
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Main activity for the phone app
 * Handles BLE connection, permissions, and UI updates
 */
class MainActivity : AppCompatActivity() {

    private lateinit var bleClientManager: BleClientManager
    private lateinit var notificationRepository: NotificationRepository
    
    // UI elements
    private lateinit var statusText: TextView
    private lateinit var statusIndicator: View
    private lateinit var lastNotificationText: TextView
    private lateinit var btnReconnect: Button
    private lateinit var btnSendTest: Button
    private lateinit var btnNotificationSettings: Button
    private lateinit var debugLog: TextView
    
    private val debugMessages = mutableListOf<String>()
    
    // Permission launcher
    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val allGranted = permissions.entries.all { it.value }
        
        if (allGranted) {
            logDebug("Permissions granted")
            initializeBle()
        } else {
            logDebug("Permissions denied")
            showPermissionDeniedDialog()
        }
    }
    
    // Bluetooth enable launcher
    private val enableBluetoothLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (bleClientManager.isBluetoothEnabled()) {
            logDebug("Bluetooth enabled")
            initializeBle()
        } else {
            logDebug("Bluetooth not enabled")
            Toast.makeText(this, R.string.error_bluetooth_disabled, Toast.LENGTH_SHORT).show()
        }
    }
    
    // Notification sent receiver
    private val notificationSentReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == NotificationCaptureService.ACTION_NOTIFICATION_SENT) {
                val app = intent.getStringExtra(NotificationCaptureService.EXTRA_NOTIFICATION_APP) ?: ""
                val title = intent.getStringExtra(NotificationCaptureService.EXTRA_NOTIFICATION_TITLE) ?: ""
                val text = intent.getStringExtra(NotificationCaptureService.EXTRA_NOTIFICATION_TEXT) ?: ""
                val timestamp = intent.getLongExtra(NotificationCaptureService.EXTRA_NOTIFICATION_TIMESTAMP, 0L)
                
                updateLastNotification(app, title, text, timestamp)
            }
        }
    }
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        
        initializeViews()
        
        bleClientManager = BleClientManager(this)
        notificationRepository = NotificationRepository(this)
        
        setupBleCallbacks()
        setupClickListeners()
        observeConnectionState()
        
        // Check BLE support
        if (!bleClientManager.isBleSupported()) {
            showError(getString(R.string.error_ble_not_supported))
            return
        }
        
        // Request permissions
        checkAndRequestPermissions()
    }
    
    override fun onResume() {
        super.onResume()
        
        // Register notification receiver
        val filter = IntentFilter(NotificationCaptureService.ACTION_NOTIFICATION_SENT)
        registerReceiver(notificationSentReceiver, filter, RECEIVER_NOT_EXPORTED)
    }
    
    override fun onPause() {
        super.onPause()
        
        // Unregister notification receiver
        try {
            unregisterReceiver(notificationSentReceiver)
        } catch (e: Exception) {
            Log.e(TAG, "Error unregistering receiver", e)
        }
    }
    
    override fun onDestroy() {
        super.onDestroy()
        bleClientManager.cleanup()
    }
    
    /**
     * Initialize UI views
     */
    private fun initializeViews() {
        statusText = findViewById(R.id.statusText)
        statusIndicator = findViewById(R.id.statusIndicator)
        lastNotificationText = findViewById(R.id.lastNotificationText)
        btnReconnect = findViewById(R.id.btnReconnect)
        btnSendTest = findViewById(R.id.btnSendTest)
        btnNotificationSettings = findViewById(R.id.btnNotificationSettings)
        debugLog = findViewById(R.id.debugLog)
    }
    
    /**
     * Setup click listeners
     */
    private fun setupClickListeners() {
        btnReconnect.setOnClickListener {
            logDebug("Reconnect button clicked")
            reconnect()
        }
        
        btnSendTest.setOnClickListener {
            logDebug("Send test button clicked")
            sendTestNotification()
        }
        
        btnNotificationSettings.setOnClickListener {
            logDebug("Notification settings button clicked")
            openNotificationSettings()
        }
    }
    
    /**
     * Check and request required permissions
     */
    private fun checkAndRequestPermissions() {
        val permissionsToRequest = mutableListOf<String>()
        
        // BLE permissions
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_SCAN)
                != PackageManager.PERMISSION_GRANTED
            ) {
                permissionsToRequest.add(Manifest.permission.BLUETOOTH_SCAN)
            }
            
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT)
                != PackageManager.PERMISSION_GRANTED
            ) {
                permissionsToRequest.add(Manifest.permission.BLUETOOTH_CONNECT)
            }
        }
        
        // Notification permission (Android 13+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                permissionsToRequest.add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        
        if (permissionsToRequest.isNotEmpty()) {
            logDebug("Requesting permissions: ${permissionsToRequest.joinToString()}")
            requestPermissionLauncher.launch(permissionsToRequest.toTypedArray())
        } else {
            logDebug("All permissions granted")
            initializeBle()
        }
    }
    
    /**
     * Initialize BLE and start scanning
     */
    private fun initializeBle() {
        if (!bleClientManager.isBluetoothEnabled()) {
            logDebug("Bluetooth not enabled, requesting...")
            val enableBtIntent = Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)
            enableBluetoothLauncher.launch(enableBtIntent)
            return
        }
        
        logDebug("Starting BLE scan...")
        bleClientManager.startScanning()
    }
    
    /**
     * Reconnect to watch
     */
    private fun reconnect() {
        bleClientManager.disconnect()
        initializeBle()
    }
    
    /**
     * Send test notification
     */
    private fun sendTestNotification() {
        val testNotification = NotificationPayload(
            id = UUID.randomUUID().toString(),
            pkg = packageName,
            app = "BLE Sync Test",
            title = getString(R.string.test_notification_title),
            text = getString(R.string.test_notification_body),
            timestamp = System.currentTimeMillis()
        )
        
        bleClientManager.sendNotification(testNotification)
        logDebug("Sent test notification")
    }
    
    /**
     * Open notification listener settings
     */
    private fun openNotificationSettings() {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
        startActivity(intent)
    }
    
    /**
     * Setup BLE callbacks
     */
    private fun setupBleCallbacks() {
        bleClientManager.onConnectionStateChanged = { state ->
            runOnUiThread {
                updateConnectionStatus(state)
            }
        }
        
        bleClientManager.onNotificationSent = { success, error ->
            runOnUiThread {
                if (success) {
                    logDebug("✓ Notification sent successfully")
                } else {
                    logDebug("✗ Failed to send: $error")
                }
            }
        }
    }
    
    /**
     * Observe connection state flow
     */
    private fun observeConnectionState() {
        lifecycleScope.launch {
            bleClientManager.connectionState.collectLatest { state ->
                updateConnectionStatus(state)
            }
        }
        
        lifecycleScope.launch {
            bleClientManager.connectedDevice.collectLatest { device ->
                if (device != null && ActivityCompat.checkSelfPermission(
                        this@MainActivity,
                        Manifest.permission.BLUETOOTH_CONNECT
                    ) == PackageManager.PERMISSION_GRANTED
                ) {
                    logDebug("Connected to: ${device.name ?: device.address}")
                }
            }
        }
    }
    
    /**
     * Update connection status UI
     */
    private fun updateConnectionStatus(state: BleClientManager.ConnectionState) {
        when (state) {
            BleClientManager.ConnectionState.DISCONNECTED -> {
                statusText.text = getString(R.string.status_disconnected)
                statusIndicator.setBackgroundColor(getColor(android.R.color.holo_red_dark))
                btnReconnect.isEnabled = true
                btnSendTest.isEnabled = false
                logDebug("Status: Disconnected")
            }
            
            BleClientManager.ConnectionState.SCANNING -> {
                statusText.text = getString(R.string.status_scanning)
                statusIndicator.setBackgroundColor(getColor(android.R.color.holo_orange_dark))
                btnReconnect.isEnabled = false
                btnSendTest.isEnabled = false
                logDebug("Status: Scanning...")
            }
            
            BleClientManager.ConnectionState.CONNECTING -> {
                statusText.text = getString(R.string.status_connecting)
                statusIndicator.setBackgroundColor(getColor(android.R.color.holo_orange_dark))
                btnReconnect.isEnabled = false
                btnSendTest.isEnabled = false
                logDebug("Status: Connecting...")
            }
            
            BleClientManager.ConnectionState.CONNECTED -> {
                val device = bleClientManager.connectedDevice.value
                val deviceName = if (device != null && ActivityCompat.checkSelfPermission(
                        this,
                        Manifest.permission.BLUETOOTH_CONNECT
                    ) == PackageManager.PERMISSION_GRANTED
                ) {
                    device.name ?: device.address
                } else {
                    "Watch"
                }
                
                statusText.text = getString(R.string.status_connected, deviceName)
                statusIndicator.setBackgroundColor(getColor(android.R.color.holo_green_dark))
                btnReconnect.isEnabled = true
                btnSendTest.isEnabled = true
                logDebug("Status: Connected to $deviceName")
            }
            
            BleClientManager.ConnectionState.ERROR -> {
                statusText.text = "Error"
                statusIndicator.setBackgroundColor(getColor(android.R.color.holo_red_dark))
                btnReconnect.isEnabled = true
                btnSendTest.isEnabled = false
                logDebug("Status: Error")
            }
        }
    }
    
    /**
     * Update last notification UI
     */
    private fun updateLastNotification(app: String, title: String, text: String, timestamp: Long) {
        val timeStr = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(timestamp))
        val displayText = "$app: $title\n$text\n$timeStr"
        lastNotificationText.text = displayText
        logDebug("Notification sent: $app - $title")
    }
    
    /**
     * Show error message
     */
    private fun showError(message: String) {
        AlertDialog.Builder(this)
            .setTitle("Error")
            .setMessage(message)
            .setPositiveButton("OK", null)
            .show()
        
        logDebug("ERROR: $message")
    }
    
    /**
     * Show permission denied dialog
     */
    private fun showPermissionDeniedDialog() {
        AlertDialog.Builder(this)
            .setTitle("Permissions Required")
            .setMessage(getString(R.string.permission_rationale_bluetooth))
            .setPositiveButton("Grant") { _, _ ->
                checkAndRequestPermissions()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }
    
    /**
     * Log debug message
     */
    private fun logDebug(message: String) {
        val timestamp = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
        val logMessage = "[$timestamp] $message"
        
        Log.d(TAG, message)
        
        debugMessages.add(logMessage)
        if (debugMessages.size > 50) {
            debugMessages.removeAt(0)
        }
        
        runOnUiThread {
            debugLog.text = debugMessages.joinToString("\n")
        }
    }
    
    companion object {
        private const val TAG = "MainActivity"
    }
}
