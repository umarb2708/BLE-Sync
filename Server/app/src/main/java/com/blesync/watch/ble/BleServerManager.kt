package com.blesync.watch.ble

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothGattServer
import android.bluetooth.BluetoothGattServerCallback
import android.bluetooth.BluetoothGattService
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.AdvertiseCallback
import android.bluetooth.le.AdvertiseData
import android.bluetooth.le.AdvertiseSettings
import android.bluetooth.le.BluetoothLeAdvertiser
import android.content.Context
import android.os.ParcelUuid
import android.util.Log
import com.blesync.watch.model.NotificationPayload
import com.blesync.watch.util.BleConstants
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Manages BLE GATT server operations for the watch
 * Acts as BLE Peripheral/Server to receive notifications from phone
 */
class BleServerManager(private val context: Context) {

    private val bluetoothManager: BluetoothManager =
        context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
    
    private val bluetoothAdapter: BluetoothAdapter? = bluetoothManager.adapter
    private var bluetoothLeAdvertiser: BluetoothLeAdvertiser? = null
    private var bluetoothGattServer: BluetoothGattServer? = null
    
    // Server state
    private val _serverState = MutableStateFlow(ServerState.STOPPED)
    val serverState: StateFlow<ServerState> = _serverState.asStateFlow()
    
    // Connected device
    private val _connectedDevice = MutableStateFlow<BluetoothDevice?>(null)
    val connectedDevice: StateFlow<BluetoothDevice?> = _connectedDevice.asStateFlow()
    
    // Callbacks
    var onNotificationReceived: ((NotificationPayload) -> Unit)? = null
    var onServerStateChanged: ((ServerState) -> Unit)? = null
    
    enum class ServerState {
        STOPPED,
        ADVERTISING,
        CONNECTED
    }
    
    /**
     * Check if BLE is supported
     */
    fun isBleSupported(): Boolean {
        return bluetoothAdapter != null
    }
    
    /**
     * Check if Bluetooth is enabled
     */
    fun isBluetoothEnabled(): Boolean {
        return bluetoothAdapter?.isEnabled == true
    }
    
    /**
     * Start GATT server and advertising
     */
    fun startServer(): Boolean {
        if (!isBluetoothEnabled()) {
            Log.e(TAG, "Bluetooth is not enabled")
            return false
        }
        
        // Initialize GATT server
        if (!initializeGattServer()) {
            Log.e(TAG, "Failed to initialize GATT server")
            return false
        }
        
        // Start advertising
        if (!startAdvertising()) {
            Log.e(TAG, "Failed to start advertising")
            stopServer()
            return false
        }
        
        updateServerState(ServerState.ADVERTISING)
        Log.d(TAG, "BLE server started successfully")
        return true
    }
    
    /**
     * Stop GATT server and advertising
     */
    fun stopServer() {
        stopAdvertising()
        
        bluetoothGattServer?.let { server ->
            server.clearServices()
            server.close()
        }
        bluetoothGattServer = null
        
        _connectedDevice.value = null
        updateServerState(ServerState.STOPPED)
        
        Log.d(TAG, "BLE server stopped")
    }
    
    /**
     * Initialize GATT server with custom service
     */
    private fun initializeGattServer(): Boolean {
        try {
            bluetoothGattServer = bluetoothManager.openGattServer(context, gattServerCallback)
            
            if (bluetoothGattServer == null) {
                Log.e(TAG, "Failed to open GATT server")
                return false
            }
            
            // Create custom service
            val service = BluetoothGattService(
                BleConstants.SERVICE_UUID,
                BluetoothGattService.SERVICE_TYPE_PRIMARY
            )
            
            // Create characteristic for notification data
            val characteristic = BluetoothGattCharacteristic(
                BleConstants.CHARACTERISTIC_UUID,
                BluetoothGattCharacteristic.PROPERTY_WRITE or
                        BluetoothGattCharacteristic.PROPERTY_READ,
                BluetoothGattCharacteristic.PERMISSION_WRITE or
                        BluetoothGattCharacteristic.PERMISSION_READ
            )
            
            // Add characteristic to service
            service.addCharacteristic(characteristic)
            
            // Add service to GATT server
            val success = bluetoothGattServer?.addService(service) == true
            
            if (success) {
                Log.d(TAG, "GATT service added successfully")
            } else {
                Log.e(TAG, "Failed to add GATT service")
            }
            
            return success
            
        } catch (e: Exception) {
            Log.e(TAG, "Error initializing GATT server", e)
            return false
        }
    }
    
    /**
     * Start BLE advertising
     */
    private fun startAdvertising(): Boolean {
        bluetoothLeAdvertiser = bluetoothAdapter?.bluetoothLeAdvertiser
        
        if (bluetoothLeAdvertiser == null) {
            Log.e(TAG, "BluetoothLeAdvertiser is null")
            return false
        }
        
        val settings = AdvertiseSettings.Builder()
            .setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_BALANCED)
            .setConnectable(true)
            .setTimeout(0)
            .setTxPowerLevel(AdvertiseSettings.ADVERTISE_TX_POWER_MEDIUM)
            .build()
        
        val data = AdvertiseData.Builder()
            .setIncludeDeviceName(true)
            .addServiceUuid(ParcelUuid(BleConstants.SERVICE_UUID))
            .build()
        
        try {
            bluetoothLeAdvertiser?.startAdvertising(settings, data, advertiseCallback)
            Log.d(TAG, "Started BLE advertising as '${BleConstants.WATCH_DEVICE_NAME}'")
            return true
        } catch (e: Exception) {
            Log.e(TAG, "Error starting advertising", e)
            return false
        }
    }
    
    /**
     * Stop BLE advertising
     */
    private fun stopAdvertising() {
        try {
            bluetoothLeAdvertiser?.stopAdvertising(advertiseCallback)
            Log.d(TAG, "Stopped BLE advertising")
        } catch (e: Exception) {
            Log.e(TAG, "Error stopping advertising", e)
        }
    }
    
    /**
     * Advertise callback
     */
    private val advertiseCallback = object : AdvertiseCallback() {
        override fun onStartSuccess(settingsInEffect: AdvertiseSettings) {
            Log.d(TAG, "Advertising started successfully")
        }
        
        override fun onStartFailure(errorCode: Int) {
            Log.e(TAG, "Advertising failed with error: $errorCode")
            updateServerState(ServerState.STOPPED)
        }
    }
    
    /**
     * GATT server callback
     */
    private val gattServerCallback = object : BluetoothGattServerCallback() {
        
        override fun onConnectionStateChange(device: BluetoothDevice, status: Int, newState: Int) {
            when (newState) {
                BluetoothProfile.STATE_CONNECTED -> {
                    Log.d(TAG, "Device connected: ${device.address}")
                    _connectedDevice.value = device
                    updateServerState(ServerState.CONNECTED)
                }
                
                BluetoothProfile.STATE_DISCONNECTED -> {
                    Log.d(TAG, "Device disconnected: ${device.address}")
                    _connectedDevice.value = null
                    updateServerState(ServerState.ADVERTISING)
                }
            }
        }
        
        override fun onCharacteristicReadRequest(
            device: BluetoothDevice,
            requestId: Int,
            offset: Int,
            characteristic: BluetoothGattCharacteristic
        ) {
            if (characteristic.uuid == BleConstants.CHARACTERISTIC_UUID) {
                Log.d(TAG, "Characteristic read request from ${device.address}")
                
                // Respond with success
                bluetoothGattServer?.sendResponse(
                    device,
                    requestId,
                    BluetoothGatt.GATT_SUCCESS,
                    0,
                    byteArrayOf()
                )
            } else {
                bluetoothGattServer?.sendResponse(
                    device,
                    requestId,
                    BluetoothGatt.GATT_FAILURE,
                    0,
                    null
                )
            }
        }
        
        override fun onCharacteristicWriteRequest(
            device: BluetoothDevice,
            requestId: Int,
            characteristic: BluetoothGattCharacteristic,
            preparedWrite: Boolean,
            responseNeeded: Boolean,
            offset: Int,
            value: ByteArray
        ) {
            if (characteristic.uuid == BleConstants.CHARACTERISTIC_UUID) {
                Log.d(TAG, "Characteristic write request from ${device.address}, ${value.size} bytes")
                
                try {
                    // Deserialize notification data
                    val notification = NotificationPayload.fromBytes(value)
                    
                    if (notification != null) {
                        Log.d(TAG, "Received notification: ${notification.app} - ${notification.title}")
                        
                        // Notify callback
                        onNotificationReceived?.invoke(notification)
                        
                        // Send success response
                        if (responseNeeded) {
                            bluetoothGattServer?.sendResponse(
                                device,
                                requestId,
                                BluetoothGatt.GATT_SUCCESS,
                                0,
                                value
                            )
                        }
                    } else {
                        Log.e(TAG, "Failed to deserialize notification")
                        
                        if (responseNeeded) {
                            bluetoothGattServer?.sendResponse(
                                device,
                                requestId,
                                BluetoothGatt.GATT_FAILURE,
                                0,
                                null
                            )
                        }
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error processing notification", e)
                    
                    if (responseNeeded) {
                        bluetoothGattServer?.sendResponse(
                            device,
                            requestId,
                            BluetoothGatt.GATT_FAILURE,
                            0,
                            null
                        )
                    }
                }
            } else {
                if (responseNeeded) {
                    bluetoothGattServer?.sendResponse(
                        device,
                        requestId,
                        BluetoothGatt.GATT_FAILURE,
                        0,
                        null
                    )
                }
            }
        }
    }
    
    /**
     * Update server state and notify callback
     */
    private fun updateServerState(state: ServerState) {
        _serverState.value = state
        onServerStateChanged?.invoke(state)
    }
    
    /**
     * Set device name for advertising
     */
    fun setDeviceName(name: String) {
        try {
            bluetoothAdapter?.name = name
            Log.d(TAG, "Device name set to: $name")
        } catch (e: Exception) {
            Log.e(TAG, "Error setting device name", e)
        }
    }
    
    companion object {
        private const val TAG = "BleServerManager"
    }
}
