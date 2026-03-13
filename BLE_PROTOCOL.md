# BLE Protocol Reference

## Quick Reference for BLE Notification Sync Protocol

### UUIDs (MUST match on both apps)

```kotlin
// Custom Service UUID
00001234-0000-1000-8000-00805f9b34fb

// Custom Characteristic UUID (Notification Data)
00005678-0000-1000-8000-00805f9b34fb
```

### Device Name
```
BLE_Watch
```

### Characteristic Properties
- **WRITE:** Phone writes notification JSON
- **READ:** Watch can read (optional, for status)
- **NOTIFY:** Not used in MVP (future: ACK mechanism)

### Data Format

**JSON Structure:**
```json
{
  "id": "unique_notification_id",
  "pkg": "com.example.app",
  "app": "App Display Name",
  "title": "Notification Title",
  "text": "Notification body text",
  "timestamp": 1773400000
}
```

**Kotlin Data Class:**
```kotlin
data class NotificationPayload(
    val id: String,          // Unique ID (from StatusBarNotification.key)
    val pkg: String,         // Package name (e.g., "com.whatsapp")
    val app: String,         // App display name (e.g., "WhatsApp")
    val title: String,       // Notification title (max 200 chars)
    val text: String,        // Notification text (max 200 chars)
    val timestamp: Long      // Unix timestamp in milliseconds
)
```

### Transmission

**Encoding:**
```kotlin
// Phone (send)
val json = Gson().toJson(payload)
val bytes = json.toByteArray(Charsets.UTF_8)
characteristic.value = bytes
gatt.writeCharacteristic(characteristic)

// Watch (receive)
val bytes = characteristic.value
val json = String(bytes, Charsets.UTF_8)
val payload = Gson().fromJson(json, NotificationPayload::class.java)
```

**Max Sizes:**
- Payload: 512 bytes
- Title: 200 characters
- Text: 200 characters

### Connection Flow

```
1. Watch: Start GATT Server
2. Watch: Start BLE Advertising (with service UUID)
3. Phone: Start BLE Scan (filter by device name)
4. Phone: Discover "BLE_Watch"
5. Phone: Connect to GATT Server
6. Phone: Discover Services
7. Phone: Find Custom Service (00001234...)
8. Phone: Find Custom Characteristic (00005678...)
9. Phone: Ready to write
```

### Write Operation

```
1. Phone: Create NotificationPayload
2. Phone: Serialize to JSON
3. Phone: Convert to UTF-8 bytes
4. Phone: Write to characteristic
5. Watch: Receive write request
6. Watch: Deserialize JSON
7. Watch: Store notification
8. Watch: Update UI
9. Watch: Vibrate
10. Watch: Send success response
```

### Error Handling

**Phone Side:**
- Scan timeout: 10 seconds
- Connection timeout: 10 seconds
- Write failure: Queue notification for retry
- Disconnection: Queue new notifications, attempt reconnect

**Watch Side:**
- Invalid JSON: Log error, send GATT_FAILURE response
- Service start failure: Show error to user
- Disconnection: Return to advertising state

### Constants Reference

```kotlin
// BleConstants.kt (MUST be identical on both apps)

object BleConstants {
    val SERVICE_UUID: UUID = 
        UUID.fromString("00001234-0000-1000-8000-00805f9b34fb")
    
    val CHARACTERISTIC_UUID: UUID = 
        UUID.fromString("00005678-0000-1000-8000-00805f9b34fb")
    
    const val WATCH_DEVICE_NAME = "BLE_Watch"
    const val MAX_NOTIFICATION_TEXT_LENGTH = 200
    const val MAX_BLE_PAYLOAD_SIZE = 512
    const val SCAN_TIMEOUT_MS = 10_000L
    const val CONNECTION_TIMEOUT_MS = 10_000L
    const val RECONNECTION_DELAY_MS = 5_000L
    const val MAX_QUEUE_SIZE = 50  // Phone only
    const val MAX_STORED_NOTIFICATIONS = 20  // Watch only
}
```

### Testing with nRF Connect

**Manual Write Test:**
1. Connect to "BLE_Watch" device
2. Navigate to service `00001234...`
3. Find characteristic `00005678...`
4. Write hex-encoded JSON or use "Text" mode:

```json
{"id":"test_1","pkg":"com.test","app":"Test","title":"Hello","text":"World","timestamp":1773400000000}
```

5. Watch should receive and display notification

### Common Issues

**Issue: Phone can't discover watch**
- Check watch is advertising (status shows "Advertising")
- Verify UUIDs match exactly
- Check device name is "BLE_Watch"
- Try restarting watch app

**Issue: Write fails**
- Check characteristic supports WRITE property
- Verify payload < 512 bytes
- Check connection is established (not just discovered)
- Look for GATT errors in logcat

**Issue: Watch receives corrupted data**
- Verify UTF-8 encoding on both sides
- Check JSON is valid before sending
- Verify characteristic value is read correctly
- Check for MTU negotiation issues

### BLE Permissions Cheat Sheet

**Android 12+ (Phone):**
```xml
<uses-permission android:name="android.permission.BLUETOOTH_SCAN"
    android:usesPermissionFlags="neverForLocation" />
<uses-permission android:name="android.permission.BLUETOOTH_CONNECT" />
```

**Android 8 (Watch):**
```xml
<uses-permission android:name="android.permission.BLUETOOTH" />
<uses-permission android:name="android.permission.BLUETOOTH_ADMIN" />
```

### Debugging Commands

```bash
# Monitor BLE activity (Phone)
adb logcat | grep -E "BLE|BluetoothGatt"

# Monitor BLE activity (Watch)
adb logcat | grep -E "BLE|BluetoothGattServer"

# Check Bluetooth status
adb shell dumpsys bluetooth_manager

# Force scan for devices
adb shell cmd bluetooth_manager set-scan-mode 3
```

### Performance Tips

1. **MTU Negotiation:** Request larger MTU for bigger payloads
   ```kotlin
   gatt.requestMtu(512)
   ```

2. **Throttle Writes:** Max 1 write/second to avoid overwhelming BLE stack

3. **Batch Notifications:** Future improvement - send multiple in one payload

4. **Connection Intervals:** Use `BALANCED` mode for good latency/battery trade-off

### Security Notes (MVP has none)

⚠️ **Current MVP is NOT secure:**
- No encryption
- No authentication
- No device pairing requirement
- Plain text data transmission

**Production TODO:**
- Add BLE pairing requirement
- Implement characteristic-level encryption
- Add device whitelisting
- Use Android Keystore for keys

---

**Document Version:** 1.0  
**Last Updated:** March 13, 2026
