# BLE Notification Sync - Testing Plan

## Overview
This document outlines a comprehensive step-by-step testing plan for the BLE Notification Sync system.

## Prerequisites

### Hardware
- Android phone running Android 14 (or 12+)
- FireBoltt Click watch running Android 8 (or any Android 8+ device for testing)
- Both devices must support BLE

### Software
- Android Studio (latest version recommended)
- ADB (Android Debug Bridge)
- Optional: nRF Connect app for BLE debugging

## Build Instructions

### Building the Phone App (Client)

1. **Open in Android Studio:**
   ```bash
   cd "BLE Sync/Client"
   # Open this folder in Android Studio
   ```

2. **Sync Gradle:**
   - File → Sync Project with Gradle Files
   - Wait for dependencies to download

3. **Connect Phone:**
   - Enable Developer Options on phone
   - Enable USB Debugging
   - Connect via USB
   - Authorize computer when prompted

4. **Build and Install:**
   - Click Run (▶️) or press Shift+F10
   - Select your phone from device list
   - Wait for build and installation

### Building the Watch App (Server)

1. **Open in Android Studio:**
   ```bash
   cd "BLE Sync/Server"
   # Open this folder in Android Studio
   ```

2. **Sync Gradle:**
   - File → Sync Project with Gradle Files

3. **Connect Watch:**
   - Enable Developer Options on watch
   - Enable USB Debugging or ADB over WiFi
   - Connect to computer

4. **Build and Install:**
   - Click Run (▶️)
   - Select your watch from device list
   - Wait for build and installation

## Phase 1: Watch BLE Server Testing

**Objective:** Verify that the watch can start a BLE GATT server and advertise correctly.

### Test 1.1: App Launch and UI
1. Launch the watch app
2. **Expected:** 
   - App launches without crashes
   - UI displays "Server Stopped" status
   - Status indicator is red
   - "Start Server" button is visible
   - Empty notifications list

### Test 1.2: Start BLE Server
1. Tap "Start Server" button
2. **Expected:**
   - Status changes to "Advertising"
   - Status indicator turns orange
   - Button text changes to "Stop Server"
   - No errors in logcat

3. **Verify via Logcat:**
   ```bash
   adb logcat | grep BleServerManager
   ```
   - Look for "BLE server started successfully"
   - Look for "Started BLE advertising as 'BLE_Watch'"

### Test 1.3: Verify Advertising with nRF Connect
1. Install nRF Connect app on a different phone
2. Open nRF Connect and scan for devices
3. **Expected:**
   - Device named "BLE_Watch" appears in scan results
   - Service UUID "00001234-0000-1000-8000-00805f9b34fb" is visible
   - Can connect to the device
   - Can discover services and see characteristic "00005678-0000-1000-8000-00805f9b34fb"

### Test 1.4: Test Write via nRF Connect
1. Connect to watch from nRF Connect
2. Navigate to the custom characteristic
3. Write test JSON:
   ```json
   {"id":"test_1","pkg":"com.test","app":"Test App","title":"Test Title","text":"Test message","timestamp":1773400000000}
   ```
4. **Expected:**
   - Watch receives notification
   - Watch vibrates
   - Notification appears in watch UI
   - Notification shows:
     - App: "Test App"
     - Title: "Test Title"
     - Text: "Test message"
     - Relative time

### Test 1.5: Stop Server
1. Tap "Stop Server" button
2. **Expected:**
   - Status changes to "Server Stopped"
   - Status indicator turns red
   - Button text changes to "Start Server"
   - Device no longer visible in nRF Connect scan

**✓ Phase 1 Complete:** Watch BLE server is working correctly.

---

## Phase 2: Phone BLE Client Testing

**Objective:** Verify that the phone can scan, connect to watch, and send test notifications.

### Test 2.1: App Launch and Permissions
1. Launch the phone app
2. **Expected:**
   - Permission request dialog appears
   - Requests: BLUETOOTH_SCAN, BLUETOOTH_CONNECT (Android 12+)

3. Grant all permissions
4. **Expected:**
   - If Bluetooth is off, request to enable Bluetooth
   - App starts BLE scan automatically
   - Status shows "Scanning for watch..."
   - Status indicator is orange

### Test 2.2: Discover and Connect to Watch
**Prerequisites:** Watch app is running and advertising

1. Phone app should automatically discover watch
2. **Expected:**
   - Within 10 seconds, status changes to "Connecting..."
   - Then status changes to "Connected to BLE_Watch"
   - Status indicator turns green
   - "Send Test Notification" button becomes enabled

3. **Verify via Logcat:**
   ```bash
   adb logcat | grep BleClientManager
   ```
   - Look for "Found device: BLE_Watch"
   - Look for "Connected to GATT server"
   - Look for "Services discovered"
   - Look for "Found target characteristic"

### Test 2.3: Send Test Notification
1. Tap "Send Test Notification" button
2. **Expected:**
   - Phone logcat shows "Notification sent successfully"
   - Watch receives notification
   - Watch vibrates
   - Watch UI updates with test notification:
     - App: "BLE Sync Test"
     - Title: "Test Notification"
     - Text: "This is a test notification from BLE Sync"

3. Phone UI shows:
   - Last notification sent updates with test notification details

### Test 2.4: Reconnection
1. On watch, tap "Stop Server"
2. **Expected:**
   - Phone status changes to "Disconnected"
   - Status indicator turns red

3. On watch, tap "Start Server"
4. Tap "Reconnect" button on phone
5. **Expected:**
   - Phone scans again
   - Discovers watch
   - Reconnects successfully
   - Status shows "Connected"

### Test 2.5: Connection Stability
1. Keep devices connected
2. Wait for 5 minutes
3. **Expected:**
   - Connection remains stable
   - No disconnections
   - Can still send test notifications

**✓ Phase 2 Complete:** Phone-to-watch BLE communication is working.

---

## Phase 3: Notification Capture Testing

**Objective:** Verify that the phone captures real notifications and sends them to the watch.

### Test 3.1: Enable Notification Listener
1. On phone app, tap "Open Notification Settings"
2. **Expected:**
   - Opens system notification listener settings
   - "BLE Sync Phone" app is listed

3. Enable notification access for "BLE Sync Phone"
4. Return to app

### Test 3.2: Test with Real Notification
**Prerequisites:** Phone and watch are connected

1. Send yourself a test notification (e.g., WhatsApp, SMS, email)
2. **Expected:**
   - Phone captures notification
   - Phone sends notification to watch
   - Watch receives and displays notification
   - Watch vibrates
   - Notification appears in watch list with:
     - Correct app name
     - Correct title
     - Correct text
     - Recent timestamp

3. **Verify via Logcat (Phone):**
   ```bash
   adb logcat | grep NotificationCapture
   ```
   - Look for "Captured notification: [app] - [title]"
   - Look for "Notification sent successfully"

4. **Verify via Logcat (Watch):**
   ```bash
   adb logcat | grep BleServerManager
   ```
   - Look for "Received notification: [app] - [title]"

### Test 3.3: Multiple Notifications
1. Send 5 different notifications from various apps
2. **Expected:**
   - All notifications appear on watch
   - Notifications are in reverse chronological order (newest first)
   - Each notification shows correct app name, title, text
   - Timestamps update correctly

### Test 3.4: Long Notification Text
1. Send a notification with very long text (>200 characters)
2. **Expected:**
   - Notification is sent successfully
   - Text is truncated to 200 characters
   - Ends with "..."
   - No crashes

### Test 3.5: Notification Filtering
1. Send a low-priority notification (e.g., system notification)
2. **Expected:**
   - Low-priority notifications are ignored
   - Not sent to watch
   - Logcat shows "Ignoring low priority notification"

### Test 3.6: Duplicate Prevention
1. Send the same notification twice quickly
2. **Expected:**
   - Only one instance appears on watch
   - Logcat shows "Notification already sent"

**✓ Phase 3 Complete:** Real notification capture and sync is working.

---

## Phase 4: Reliability and Edge Cases

**Objective:** Test system reliability under various conditions.

### Test 4.1: Notification Queue When Disconnected
1. Disconnect watch from phone (stop watch server)
2. Send 3 notifications on phone
3. **Expected:**
   - Notifications are queued on phone
   - Logcat shows "Queued notification (not connected)"

4. Reconnect watch to phone
5. **Expected:**
   - Queued notifications are sent automatically
   - All 3 notifications appear on watch
   - Sent with 1-second delay between each

### Test 4.2: Large Queue
1. Disconnect watch
2. Send 10 notifications
3. Reconnect watch
4. **Expected:**
   - All notifications are sent to watch
   - No crashes or errors
   - Sending throttled at 1 notification/second

### Test 4.3: App Restart (Phone)
1. While connected, force stop phone app
2. Restart phone app
3. **Expected:**
   - App requests permissions again (if needed)
   - Automatically scans and reconnects to watch
   - Queued notifications (if any) are sent

### Test 4.4: App Restart (Watch)
1. While connected, force stop watch app
2. Restart watch app
3. **Expected:**
   - Server starts automatically
   - Phone detects disconnection
   - Phone attempts reconnection
   - Connection re-established successfully

### Test 4.5: Bluetooth Toggle
1. While connected, disable Bluetooth on phone
2. **Expected:**
   - Connection lost
   - Status shows "Disconnected" or "Error"

3. Re-enable Bluetooth on phone
4. Tap "Reconnect"
5. **Expected:**
   - Scan starts
   - Watch discovered
   - Connection re-established

### Test 4.6: Out of Range
1. While connected, move devices far apart (>10 meters)
2. **Expected:**
   - Connection eventually drops
   - Phone status shows "Disconnected"
   - Watch status shows "Advertising"

3. Move devices back in range
4. **Expected:**
   - Phone automatically attempts reconnection
   - Connection re-established

### Test 4.7: Rapid Notifications
1. Send 20 notifications rapidly (within 10 seconds)
2. **Expected:**
   - All notifications captured
   - Sent to watch as quickly as BLE allows
   - No crashes
   - No data loss
   - All notifications appear on watch (may take time)

### Test 4.8: Battery Saver Mode
1. Enable battery saver on phone
2. Send notifications
3. **Expected:**
   - Notifications still captured and sent
   - May have slight delays
   - No crashes

**✓ Phase 4 Complete:** System is reliable under various conditions.

---

## Phase 5: UI and User Experience

### Test 5.1: Phone UI Updates
1. Send a notification
2. **Expected:**
   - "Last Notification Sent" updates immediately
   - Shows app name, title, text preview, timestamp
   - Debug log updates with relevant messages

### Test 5.2: Watch Notification List
1. Send 10 notifications
2. **Expected:**
   - Watch displays all 10 notifications
   - List is scrollable
   - Newest notification at top
   - Each shows app, title, text, relative time

### Test 5.3: Watch Notification Count
1. Clear all notifications on watch
2. Send 5 notifications
3. **Expected:**
   - Notification count shows "5 notifications"
   - Matches actual list count

### Test 5.4: Clear Notifications
1. Tap "Clear All" on watch
2. **Expected:**
   - All notifications removed from list
   - List shows "No notifications yet"
   - Count shows "No notifications"

### Test 5.5: Timestamp Updates
1. Send a notification
2. Wait 1 minute
3. **Expected:**
   - Timestamp updates from "Just now" to "1m ago"
   - Updates automatically without user action

**✓ Phase 5 Complete:** UI is functional and user-friendly.

---

## Known Issues and Limitations

### Platform Limitations
1. **Android 8-11:** May require location permission for BLE scanning
2. **Battery Optimization:** May kill NotificationListenerService in background
3. **BLE MTU:** Limited to 512 bytes max payload
4. **Connection Stability:** BLE connections can be unreliable

### App Limitations (MVP)
1. No notification persistence across app restarts
2. No bidirectional sync (watch can't dismiss on phone)
3. No notification actions (reply, dismiss)
4. No notification grouping
5. Limited filtering (only basic priority filtering)
6. No encryption (plain text BLE transmission)

### Troubleshooting

#### Phone can't find watch
- Ensure watch server is running and advertising
- Check Bluetooth is enabled on both devices
- Try restarting both apps
- Verify device names match (BLE_Watch)
- Check logcat for errors

#### Notifications not captured
- Verify notification listener permission is granted
- Check app is not battery optimized
- Verify notifications are not low priority
- Restart NotificationListenerService

#### Connection drops frequently
- Move devices closer together
- Reduce interference (WiFi, other BLE devices)
- Ensure devices are not in battery saver mode
- Check for Android system BLE issues

#### Watch doesn't vibrate
- Check vibration permission is granted
- Verify vibrator is working (test with other apps)
- Check watch is not in silent mode

## Performance Benchmarks

### Expected Performance
- **Scan time:** < 10 seconds
- **Connection time:** < 5 seconds  
- **Notification latency:** < 1 second (when connected)
- **Max notification rate:** ~1 per second
- **Max payload size:** 512 bytes
- **Queue capacity:** 50 notifications
- **Storage capacity (watch):** 20 notifications

## ADB Commands for Testing

### Phone Logcat
```bash
# Full app logs
adb logcat -s BleClientManager NotificationCapture MainActivity NotificationRepository

# BLE only
adb logcat | grep -E "BLE|Bluetooth"

# Clear and follow
adb logcat -c && adb logcat -s MainActivity
```

### Watch Logcat
```bash
# Full app logs
adb logcat -s BleServerManager MainActivity NotificationStore

# Clear and follow
adb logcat -c && adb logcat -s MainActivity
```

### Force Stop Apps
```bash
# Phone
adb shell am force-stop com.blesync.phone

# Watch
adb shell am force-stop com.blesync.watch
```

### Send Test Notification (Phone)
```bash
adb shell cmd notification post -t "Test Title" "com.blesync.test" "Test notification body"
```

### Check Permissions
```bash
# Phone
adb shell dumpsys package com.blesync.phone | grep permission

# Watch
adb shell dumpsys package com.blesync.watch | grep permission
```

## Sign-Off Checklist

Before considering testing complete, verify:

- [ ] Watch BLE server starts and advertises correctly
- [ ] nRF Connect can connect and write to watch
- [ ] Phone discovers and connects to watch automatically
- [ ] Test notifications send successfully
- [ ] Real notifications are captured and sent
- [ ] Notifications display correctly on watch
- [ ] Watch vibrates on notification received
- [ ] Disconnection and reconnection works
- [ ] Notifications queue when disconnected
- [ ] Queued notifications send on reconnect
- [ ] App survives restarts on both sides
- [ ] Bluetooth toggle doesn't break functionality
- [ ] Multiple rapid notifications handled correctly
- [ ] Long text is truncated properly
- [ ] UI updates correctly on both apps
- [ ] Clear notifications works
- [ ] No crashes under normal use
- [ ] No memory leaks (verify via Android Profiler)
- [ ] Battery usage is reasonable

## Next Steps After Testing

Once MVP testing is complete:

1. **Gather User Feedback:** Test with real users
2. **Performance Optimization:** Profile and optimize battery/memory
3. **Implement Encryption:** Add BLE security
4. **Add Persistence:** SQLite/Room for notification storage
5. **Notification Actions:** Quick reply, dismiss
6. **Better Filtering:** User-configurable app whitelist
7. **Wear OS Support:** Migrate watch to Wear OS when ready

---

**Document Version:** 1.0  
**Last Updated:** March 13, 2026  
**Status:** Ready for Testing
