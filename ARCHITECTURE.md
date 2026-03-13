# BLE Notification Sync System Architecture

## Overview
A two-part Android application system that syncs notifications from an Android 14 phone to a FireBoltt Click watch (Android 8) using Bluetooth Low Energy (BLE) only.

## System Architecture

### Components

#### Phone App (BLE Central/Client)
- **Role**: BLE Central, GATT Client
- **Platform**: Android 14
- **Location**: `Client/` folder

**Modules:**
1. **MainActivity**: UI controller, permission handler, BLE status display
2. **NotificationCaptureService**: NotificationListenerService implementation
3. **BleClientManager**: BLE scanning, connection, and GATT operations
4. **NotificationRepository**: Queue management for offline notifications
5. **NotificationPayload**: Data model for notifications

#### Watch App (BLE Peripheral/Server)
- **Role**: BLE Peripheral, GATT Server
- **Platform**: Android 8
- **Location**: `Server/` folder

**Modules:**
1. **MainActivity**: UI controller, notification display
2. **BleServerManager**: BLE advertising and GATT server
3. **NotificationStore**: In-memory notification storage
4. **NotificationPayload**: Data model (same as phone)

## BLE Protocol

### Service & Characteristic
```kotlin
Service UUID:      "00001234-0000-1000-8000-00805f9b34fb"
Characteristic UUID: "00005678-0000-1000-8000-00805f9b34fb"
```

### Characteristic Properties
- **WRITE**: Phone writes notification data
- **READ**: Optional - for watch status
- **NOTIFY**: Optional - for ACK/status updates

### Data Format
JSON payload structure:
```json
{
  "id": "notif_123",
  "pkg": "com.whatsapp",
  "app": "WhatsApp",
  "title": "Akhil",
  "text": "Call me when free",
  "timestamp": 1773400000
}
```

## Communication Flow

### Initial Setup
1. Watch app starts → Initializes GATT server → Starts advertising
2. Phone app starts → Requests permissions → Scans for watch
3. Phone discovers watch → Connects → Discovers services
4. Connection established ✓

### Notification Sync
1. Phone receives system notification
2. NotificationListenerService captures notification data
3. Notification serialized to JSON
4. BleClientManager writes to watch characteristic
5. Watch BleServerManager receives write request
6. Watch deserializes and stores notification
7. Watch UI updates to display notification
8. Watch vibrates (optional)

### Disconnection Handling
1. Connection lost detected
2. Phone queues new notifications locally
3. Phone attempts reconnection (exponential backoff)
4. On reconnect, send queued notifications
5. Clear queue on success

## Data Layer

### NotificationPayload (Kotlin Data Class)
```kotlin
data class NotificationPayload(
    val id: String,
    val pkg: String,
    val app: String,
    val title: String,
    val text: String,
    val timestamp: Long
)
```

### Storage
- **Phone**: Queue of max 50 notifications (in-memory/SharedPreferences)
- **Watch**: Last 20 notifications (in-memory list)

## Permission Requirements

### Phone App (Android 14)
```xml
<!-- BLE -->
<uses-permission android:name="android.permission.BLUETOOTH" />
<uses-permission android:name="android.permission.BLUETOOTH_ADMIN" />
<uses-permission android:name="android.permission.BLUETOOTH_SCAN" 
    android:usesPermissionFlags="neverForLocation" />
<uses-permission android:name="android.permission.BLUETOOTH_CONNECT" />

<!-- Notification Access -->
<uses-permission android:name="android.permission.BIND_NOTIFICATION_LISTENER_SERVICE" />

<!-- BLE feature -->
<uses-feature android:name="android.hardware.bluetooth_le" android:required="true" />
```

**Runtime Permissions:**
- BLUETOOTH_SCAN (Android 12+)
- BLUETOOTH_CONNECT (Android 12+)
- POST_NOTIFICATIONS (Android 13+) - for test notifications
- Notification Listener Access (Settings redirect)

### Watch App (Android 8)
```xml
<!-- BLE -->
<uses-permission android:name="android.permission.BLUETOOTH" />
<uses-permission android:name="android.permission.BLUETOOTH_ADMIN" />

<!-- Vibration -->
<uses-permission android:name="android.permission.VIBRATE" />

<!-- BLE feature -->
<uses-feature android:name="android.hardware.bluetooth_le" android:required="true" />
```

**Runtime Permissions:**
- None required for Android 8 (all declared in manifest)

## UI Design

### Phone App UI
**MainActivity:**
- Connection status indicator (Connected/Disconnected)
- Watch device name/address
- Last notification sent (title + timestamp)
- "Reconnect" button
- "Send Test Notification" button
- "Open Notification Settings" button (for permission)

### Watch App UI
**MainActivity:**
- Server status indicator (Advertising/Connected)
- Notification count
- RecyclerView/ListView showing last 20 notifications:
  - App name
  - Title
  - Body (truncated if long)
  - Timestamp (relative: "2m ago")

## Error Handling

### Phone App
- BLE not supported → Show error, disable features
- BLE disabled → Prompt to enable
- Watch not found → Show "Searching..." state
- Connection failed → Retry with exponential backoff
- Write failed → Queue notification for retry
- Permission denied → Show explanation + settings redirect

### Watch App
- BLE not supported → Show error message
- Server start failed → Log error, retry
- Connection lost → Return to advertising state
- Invalid JSON received → Log error, ignore packet

## Security Considerations (MVP)
- **No encryption**: BLE communication is unencrypted in MVP
- **No authentication**: Any phone can connect to watch
- **Data exposure**: Notification content transmitted in plain text

**Production Improvements:**
- Add BLE pairing requirement
- Implement characteristic-level authentication
- Encrypt payload data
- Add device whitelisting

## Performance Considerations
- **Max payload size**: 512 bytes per BLE write (tested up to 512 bytes)
- **Write throttling**: Max 1 notification/second to avoid overwhelming BLE stack
- **Queue size limit**: 50 notifications max on phone
- **Storage limit**: 20 notifications max on watch
- **Text truncation**: Limit notification text to 200 characters

## Known Limitations

### Android Platform
1. **Location Permission**: Android 8-11 require ACCESS_FINE_LOCATION for BLE scanning
2. **Background Restrictions**: Android 8+ limit background BLE operations
3. **Battery Optimization**: May kill NotificationListenerService
4. **GATT MTU**: Default 23 bytes, need to negotiate larger MTU (up to 512)
5. **Connection Stability**: BLE connections can drop unpredictably

### App-Specific
1. No notification history persistence across app restarts
2. No bidirectional sync (watch → phone)
3. No notification actions (reply, dismiss)
4. No notification grouping
5. Limited notification filtering

## Testing Strategy

### Phase 1: Watch BLE Server
1. Run watch app
2. Verify GATT server starts
3. Verify advertising is active
4. Use nRF Connect app to scan and connect
5. Write test JSON to characteristic
6. Verify watch displays notification

### Phase 2: Phone BLE Client
1. Run phone app with watch advertising
2. Verify phone discovers watch
3. Verify connection established
4. Tap "Send Test Notification"
5. Verify watch receives and displays it

### Phase 3: Notification Capture
1. Enable Notification Listener permission for phone app
2. Send test notification (WhatsApp, SMS, etc.)
3. Verify phone captures notification
4. Verify notification sent to watch
5. Verify watch displays real notification

### Phase 4: Reliability
1. Test reconnection after watch app restart
2. Test reconnection after phone app restart
3. Test queueing during disconnection
4. Test with rapid notification bursts
5. Test with very long notification text

### Phase 5: Edge Cases
1. Disable/enable Bluetooth on both devices
2. Move devices out of range and back
3. Send notifications while disconnected
4. Restart both apps while connected
5. Test battery optimization impact

## Future Enhancements

### Short-term (Post-MVP)
1. **Persistent Storage**: SQLite/Room on both sides
2. **Notification Actions**: Quick reply, dismiss, open app
3. **Filtering**: User-configurable app whitelist/blacklist
4. **Batch Transmission**: Send multiple notifications in one write
5. **ACK System**: Confirm delivery using NOTIFY characteristic
6. **Better UI**: Material Design 3, animations, settings screen

### Medium-term
1. **Bidirectional Sync**: Watch → Phone for dismissals
2. **Notification Grouping**: Conversation threads
3. **Rich Notifications**: Images, action buttons
4. **Battery Optimization**: Intelligent sync intervals
5. **Multi-device**: Support multiple watches
6. **Wear OS Support**: Migrate watch to Wear OS when available

### Long-term
1. **End-to-end Encryption**: Secure BLE communication
2. **Cloud Backup**: Optional notification history backup
3. **Cross-platform**: iOS support
4. **Advanced Features**: Smart replies, notification insights
5. **Companion App**: Configuration and management

## Project Structure

```
BLE Sync/
├── Client/ (Phone App)
│   ├── app/
│   │   ├── src/
│   │   │   ├── main/
│   │   │   │   ├── java/com/blesync/phone/
│   │   │   │   │   ├── MainActivity.kt
│   │   │   │   │   ├── NotificationCaptureService.kt
│   │   │   │   │   ├── ble/
│   │   │   │   │   │   └── BleClientManager.kt
│   │   │   │   │   ├── model/
│   │   │   │   │   │   └── NotificationPayload.kt
│   │   │   │   │   ├── repository/
│   │   │   │   │   │   └── NotificationRepository.kt
│   │   │   │   │   └── util/
│   │   │   │   │       └── BleConstants.kt
│   │   │   │   ├── res/
│   │   │   │   │   ├── layout/
│   │   │   │   │   │   └── activity_main.xml
│   │   │   │   │   └── values/
│   │   │   │   │       └── strings.xml
│   │   │   │   └── AndroidManifest.xml
│   │   └── build.gradle.kts
│   └── settings.gradle.kts
│
└── Server/ (Watch App)
    ├── app/
    │   ├── src/
    │   │   ├── main/
    │   │   │   ├── java/com/blesync/watch/
    │   │   │   │   ├── MainActivity.kt
    │   │   │   │   ├── ble/
    │   │   │   │   │   └── BleServerManager.kt
    │   │   │   │   ├── model/
    │   │   │   │   │   └── NotificationPayload.kt
    │   │   │   │   ├── repository/
    │   │   │   │   │   └── NotificationStore.kt
    │   │   │   │   └── util/
    │   │   │   │       └── BleConstants.kt
    │   │   │   ├── res/
    │   │   │   │   ├── layout/
    │   │   │   │   │   ├── activity_main.xml
    │   │   │   │   │   └── item_notification.xml
    │   │   │   │   └── values/
    │   │   │   │       └── strings.xml
    │   │   │   └── AndroidManifest.xml
    │   └── build.gradle.kts
    └── settings.gradle.kts
```

## Build Configuration

### Minimum SDK Versions
- **Phone**: minSdk 26 (Android 8), targetSdk 34 (Android 14)
- **Watch**: minSdk 26 (Android 8), targetSdk 26

### Dependencies
- Kotlin 1.9+
- Gson for JSON serialization
- Kotlin Coroutines for async operations
- AndroidX libraries (AppCompat, RecyclerView, ConstraintLayout)

## Development Timeline Estimate
1. **Day 1-2**: Setup projects, implement BLE server on watch
2. **Day 3-4**: Implement BLE client on phone, test basic communication
3. **Day 5**: Add notification capture service
4. **Day 6-7**: Implement UI, error handling, reconnection logic
5. **Day 8**: Testing and bug fixes
6. **Day 9-10**: Polish and documentation

Total: ~10 days for a solid MVP
