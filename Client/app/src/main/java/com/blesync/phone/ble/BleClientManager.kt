package com.blesync.phone.ble

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.BluetoothLeScanner
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.core.app.ActivityCompat
import com.blesync.phone.model.NotificationPayload
import com.blesync.phone.util.BleConstants
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Manages BLE client operations for connecting to watch and sending notifications
 */
class BleClientManager(private val context: Context) {

    private val bluetoothManager: BluetoothManager =
        context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
    
    private val bluetoothAdapter: BluetoothAdapter? = bluetoothManager.adapter
    private var bluetoothLeScanner: BluetoothLeScanner? = null
    private var bluetoothGatt: BluetoothGatt? = null
    private var targetCharacteristic: BluetoothGattCharacteristic? = null
    
    private val handler = Handler(Looper.getMainLooper())
    private var scanningRunnable: Runnable? = null
    
    // Connection state
    private val _connectionState = MutableStateFlow(ConnectionState.DISCONNECTED)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()
    
    // Connected device
    private val _connectedDevice = MutableStateFlow<BluetoothDevice?>(null)
    val connectedDevice: StateFlow<BluetoothDevice?> = _connectedDevice.asStateFlow()
    
    // Callbacks
    var onConnectionStateChanged: ((ConnectionState) -> Unit)? = null
    var onNotificationSent: ((Boolean, String?) -> Unit)? = null
    
    enum class ConnectionState {
        DISCONNECTED,
        SCANNING,
        CONNECTING,
        CONNECTED,
        ERROR
    }
    
    /**
     * Check if BLE is supported on this device
     */
    fun isBleSupported(): Boolean {
        return bluetoothAdapter != null && 
               context.packageManager.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE)
    }
    
    /**
     * Check if Bluetooth is enabled
     */
    fun isBluetoothEnabled(): Boolean {
        return bluetoothAdapter?.isEnabled == true
    }
    
    /**
     * Check if we have required BLE permissions
     */
    fun hasRequiredPermissions(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ActivityCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_SCAN
            ) == PackageManager.PERMISSION_GRANTED &&
            ActivityCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            ActivityCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH
            ) == PackageManager.PERMISSION_GRANTED &&
            ActivityCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_ADMIN
            ) == PackageManager.PERMISSION_GRANTED
        }
    }
    
    /**
     * Start scanning for watch device
     */
    fun startScanning() {
        if (!hasRequiredPermissions()) {
            Log.e(TAG, "Missing BLE permissions")
            updateConnectionState(ConnectionState.ERROR)
            return
        }
        
        if (!isBluetoothEnabled()) {
            Log.e(TAG, "Bluetooth is not enabled")
            updateConnectionState(ConnectionState.ERROR)
            return
        }
        
        bluetoothLeScanner = bluetoothAdapter?.bluetoothLeScanner
        if (bluetoothLeScanner == null) {
            Log.e(TAG, "BluetoothLeScanner is null")
            updateConnectionState(ConnectionState.ERROR)
            return
        }
        
        updateConnectionState(ConnectionState.SCANNING)
        
        val scanFilter = ScanFilter.Builder()
            .setDeviceName(BleConstants.WATCH_DEVICE_NAME)
            .build()
        
        val scanSettings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()
        
        try {
            bluetoothLeScanner?.startScan(listOf(scanFilter), scanSettings, scanCallback)
            Log.d(TAG, "Started BLE scan for ${BleConstants.WATCH_DEVICE_NAME}")
            
            // Stop scan after timeout
            scanningRunnable = Runnable {
                stopScanning()
                if (_connectionState.value == ConnectionState.SCANNING) {
                    Log.w(TAG, "Scan timeout - watch not found")
                    updateConnectionState(ConnectionState.DISCONNECTED)
                }
            }
            handler.postDelayed(scanningRunnable!!, BleConstants.SCAN_TIMEOUT_MS)
            
        } catch (e: SecurityException) {
            Log.e(TAG, "SecurityException while starting scan", e)
            updateConnectionState(ConnectionState.ERROR)
        }
    }
    
    /**
     * Stop scanning
     */
    fun stopScanning() {
        if (!hasRequiredPermissions()) return
        
        try {
            bluetoothLeScanner?.stopScan(scanCallback)
            scanningRunnable?.let { handler.removeCallbacks(it) }
            Log.d(TAG, "Stopped BLE scan")
        } catch (e: SecurityException) {
            Log.e(TAG, "SecurityException while stopping scan", e)
        }
    }
    
    /**
     * Connect to a specific device
     */
    fun connectToDevice(device: BluetoothDevice) {
        if (!hasRequiredPermissions()) {
            Log.e(TAG, "Missing permissions for connection")
            return
        }
        
        stopScanning()
        updateConnectionState(ConnectionState.CONNECTING)
        
        try {
            bluetoothGatt = device.connectGatt(context, false, gattCallback)
            Log.d(TAG, "Connecting to device: ${device.address}")
        } catch (e: SecurityException) {
            Log.e(TAG, "SecurityException while connecting", e)
            updateConnectionState(ConnectionState.ERROR)
        }
    }
    
    /**
     * Disconnect from current device
     */
    fun disconnect() {
        if (!hasRequiredPermissions()) return
        
        try {
            bluetoothGatt?.disconnect()
            bluetoothGatt?.close()
            bluetoothGatt = null
            targetCharacteristic = null
            _connectedDevice.value = null
            updateConnectionState(ConnectionState.DISCONNECTED)
            Log.d(TAG, "Disconnected from device")
        } catch (e: SecurityException) {
            Log.e(TAG, "SecurityException while disconnecting", e)
        }
    }
    
    /**
     * Send notification to watch
     */
    fun sendNotification(notification: NotificationPayload) {
        if (_connectionState.value != ConnectionState.CONNECTED) {
            Log.w(TAG, "Cannot send notification - not connected")
            onNotificationSent?.invoke(false, "Not connected")
            return
        }
        
        val characteristic = targetCharacteristic
        if (characteristic == null) {
            Log.e(TAG, "Target characteristic is null")
            onNotificationSent?.invoke(false, "Characteristic not found")
            return
        }
        
        if (!hasRequiredPermissions()) {
            Log.e(TAG, "Missing permissions for write")
            onNotificationSent?.invoke(false, "Missing permissions")
            return
        }
        
        try {
            val data = notification.toBytes()
            
            // Check payload size
            if (data.size > BleConstants.MAX_BLE_PAYLOAD_SIZE) {
                Log.w(TAG, "Payload too large: ${data.size} bytes")
                onNotificationSent?.invoke(false, "Payload too large")
                return
            }
            
            // Write to characteristic
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                // Android 13+ API
                val result = bluetoothGatt?.writeCharacteristic(
                    characteristic,
                    data,
                    BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
                )
                if (result == BluetoothGatt.GATT_SUCCESS) {
                    Log.d(TAG, "Notification sent: ${notification.getDisplayString()}")
                    onNotificationSent?.invoke(true, null)
                } else {
                    Log.e(TAG, "Failed to write characteristic: $result")
                    onNotificationSent?.invoke(false, "Write failed: $result")
                }
            } else {
                // Legacy API
                characteristic.value = data
                characteristic.writeType = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
                val success = bluetoothGatt?.writeCharacteristic(characteristic) == true
                
                if (success) {
                    Log.d(TAG, "Notification write initiated: ${notification.getDisplayString()}")
                    // Note: actual success is reported in onCharacteristicWrite callback
                } else {
                    Log.e(TAG, "Failed to initiate write")
                    onNotificationSent?.invoke(false, "Write initiation failed")
                }
            }
            
        } catch (e: SecurityException) {
            Log.e(TAG, "SecurityException while sending notification", e)
            onNotificationSent?.invoke(false, "Security exception")
        } catch (e: Exception) {
            Log.e(TAG, "Error sending notification", e)
            onNotificationSent?.invoke(false, e.message)
        }
    }
    
    /**
     * BLE scan callback
     */
    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            if (!hasRequiredPermissions()) return
            
            try {
                val device = result.device
                Log.d(TAG, "Found device: ${device.name} (${device.address})")
                
                // Connect to first matching device
                connectToDevice(device)
            } catch (e: SecurityException) {
                Log.e(TAG, "SecurityException in scan callback", e)
            }
        }
        
        override fun onScanFailed(errorCode: Int) {
            Log.e(TAG, "BLE scan failed with error: $errorCode")
            updateConnectionState(ConnectionState.ERROR)
        }
    }
    
    /**
     * GATT callback for connection and service discovery
     */
    private val gattCallback = object : BluetoothGattCallback() {
        
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            if (!hasRequiredPermissions()) return
            
            try {
                when (newState) {
                    BluetoothProfile.STATE_CONNECTED -> {
                        Log.d(TAG, "Connected to GATT server")
                        _connectedDevice.value = gatt.device
                        
                        // Discover services
                        gatt.discoverServices()
                    }
                    
                    BluetoothProfile.STATE_DISCONNECTED -> {
                        Log.d(TAG, "Disconnected from GATT server")
                        _connectedDevice.value = null
                        targetCharacteristic = null
                        updateConnectionState(ConnectionState.DISCONNECTED)
                    }
                }
            } catch (e: SecurityException) {
                Log.e(TAG, "SecurityException in connection state change", e)
            }
        }
        
        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            if (status == BluetoothGatt.GATT_SUCCESS) {
                Log.d(TAG, "Services discovered")
                
                // Find our custom service and characteristic
                val service = gatt.getService(BleConstants.SERVICE_UUID)
                if (service != null) {
                    targetCharacteristic = service.getCharacteristic(BleConstants.CHARACTERISTIC_UUID)
                    
                    if (targetCharacteristic != null) {
                        Log.d(TAG, "Found target characteristic")
                        updateConnectionState(ConnectionState.CONNECTED)
                    } else {
                        Log.e(TAG, "Target characteristic not found")
                        updateConnectionState(ConnectionState.ERROR)
                        disconnect()
                    }
                } else {
                    Log.e(TAG, "Target service not found")
                    updateConnectionState(ConnectionState.ERROR)
                    disconnect()
                }
            } else {
                Log.e(TAG, "Service discovery failed with status: $status")
                updateConnectionState(ConnectionState.ERROR)
            }
        }
        
        override fun onCharacteristicWrite(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int
        ) {
            if (status == BluetoothGatt.GATT_SUCCESS) {
                Log.d(TAG, "Characteristic write successful")
                // For legacy API, report success here
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                    onNotificationSent?.invoke(true, null)
                }
            } else {
                Log.e(TAG, "Characteristic write failed with status: $status")
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                    onNotificationSent?.invoke(false, "Write callback failed: $status")
                }
            }
        }
    }
    
    /**
     * Update connection state and notify callback
     */
    private fun updateConnectionState(state: ConnectionState) {
        _connectionState.value = state
        onConnectionStateChanged?.invoke(state)
    }
    
    /**
     * Cleanup resources
     */
    fun cleanup() {
        stopScanning()
        disconnect()
    }
    
    companion object {
        private const val TAG = "BleClientManager"
    }
}
