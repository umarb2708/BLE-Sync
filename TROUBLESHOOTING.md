# Troubleshooting Guide

## Common Issues and Solutions

### Phone App Issues

#### ❌ Phone app crashes on launch

**Symptoms:**
- App crashes immediately after opening
- Shows "App keeps stopping" error

**Solutions:**
1. Check Android version is 8.0 or higher
2. Verify BLE is supported:
   ```bash
   adb shell pm list features | grep bluetooth_le
   ```
3. Check logcat for crash details:
   ```bash
   adb logcat | grep AndroidRuntime
   ```
4. Uninstall and reinstall app:
   ```bash
   adb uninstall com.blesync.phone
   # Rebuild and install in Android Studio
   ```

#### ❌ Permissions not being requested

**Symptoms:**
- No permission dialog appears
- App shows "Missing permissions" error

**Solutions:**
1. Manually grant permissions via Settings:
   ```bash
   adb shell pm grant com.blesync.phone android.permission.BLUETOOTH_SCAN
   adb shell pm grant com.blesync.phone android.permission.BLUETOOTH_CONNECT
   ```
2. Check Android version is 12+ for BLUETOOTH_SCAN/CONNECT
3. For Android 11 and below, check BLUETOOTH and BLUETOOTH_ADMIN

#### ❌ Phone can't discover watch

**Symptoms:**
- Status stuck on "Scanning..."
- Never finds watch device
- Scan times out after 10 seconds

**Solutions:**
1. **Verify watch is advertising:**
   - Watch app should show "Advertising" status
   - Status indicator should be orange
   - If not, tap "Start Server" on watch

2. **Check Bluetooth is enabled:**
   ```bash
   adb shell settings get global bluetooth_on
   # Should return 1
   ```

3. **Verify device name matches:**
   - Watch should be advertising as "BLE_Watch"
   - Check watch logcat:
   ```bash
   adb logcat | grep "Started BLE advertising"
   ```

4. **Check permissions:**
   - BLUETOOTH_SCAN must be granted
   - Location services may need to be enabled (Android 8-11)

5. **Move devices closer:**
   - Should be within 5 meters
   - Remove obstacles

6. **Restart BLE stack:**
   ```bash
   # Turn Bluetooth off and on
   adb shell am start -a android.settings.BLUETOOTH_SETTINGS
   ```

7. **Clear Bluetooth cache (advanced):**
   ```bash
   adb shell pm clear com.android.bluetooth
   # Reboot device
   ```

#### ❌ Connection fails after discovery

**Symptoms:**
- Phone finds watch
- Status changes to "Connecting..."
- Then goes back to "Disconnected" or "Error"

**Solutions:**
1. **Check watch has started GATT server:**
   ```bash
   # Watch logcat
   adb logcat | grep "GATT service added"
   ```

2. **Verify UUIDs match:**
   - Service UUID: `00001234-0000-1000-8000-00805f9b34fb`
   - Characteristic UUID: `00005678-0000-1000-8000-00805f9b34fb`
   - Must be identical in both apps

3. **Check GATT errors:**
   ```bash
   # Phone logcat
   adb logcat | grep "BluetoothGatt"
   ```

4. **Restart both apps:**
   - Force stop both apps
   - Start watch app first
   - Then start phone app

#### ❌ Notifications not being captured

**Symptoms:**
- Real notifications don't appear on watch
- Test notifications work fine
- No capture logs in logcat

**Solutions:**
1. **Enable notification listener:**
   - Phone app → Tap "Open Notification Settings"
   - Find "BLE Sync Phone" in list
   - Enable notification access

2. **Verify service is running:**
   ```bash
   adb shell dumpsys notification | grep BLE
   ```

3. **Check battery optimization:**
   - Go to Settings → Apps → BLE Sync Phone → Battery
   - Set to "Don't optimize"

4. **Restart notification service:**
   ```bash
   adb shell cmd notification allow_listener com.blesync.phone/com.blesync.phone.NotificationCaptureService
   ```

5. **Check notification priority:**
   - Low priority notifications are filtered
   - Test with high priority notification (WhatsApp, SMS)

#### ❌ Notifications not sending to watch

**Symptoms:**
- Notifications captured (logcat shows capture)
- But not appearing on watch
- Status shows "Connected"

**Solutions:**
1. **Check write operations:**
   ```bash
   # Phone logcat
   adb logcat | grep "writeCharacteristic"
   ```

2. **Verify characteristic supports WRITE:**
   - Use nRF Connect to inspect characteristic properties
   - Should show WRITE property

3. **Check payload size:**
   - Must be < 512 bytes
   - Long notifications should be truncated

4. **Test with smaller payload:**
   - Send test notification (known to be small)
   - If this works, issue is payload size

### Watch App Issues

#### ❌ Watch app crashes on launch

**Symptoms:**
- App crashes immediately
- Shows error dialog

**Solutions:**
1. Check Android version is 8.0+
2. Verify BLE is supported
3. Check logcat:
   ```bash
   adb logcat | grep AndroidRuntime
   ```
4. Uninstall and reinstall

#### ❌ Server won't start

**Symptoms:**
- Tap "Start Server" but nothing happens
- Status stays "Server Stopped"
- Error toast appears

**Solutions:**
1. **Check Bluetooth is enabled:**
   - Settings → Bluetooth → ON

2. **Verify GATT server initialization:**
   ```bash
   adb logcat | grep "openGattServer"
   ```

3. **Check for BluetoothAdapter:**
   ```bash
   adb logcat | grep "BluetoothAdapter"
   ```

4. **Restart Bluetooth:**
   - Turn off and on via Settings

5. **Reboot device:**
   - Some devices require reboot after BLE errors

#### ❌ Advertising fails

**Symptoms:**
- Server starts but status doesn't change to "Advertising"
- Logcat shows "Advertising failed"

**Solutions:**
1. **Check error code in logcat:**
   ```bash
   adb logcat | grep "Advertising failed"
   # Common codes:
   # 1 = ADVERTISE_FAILED_DATA_TOO_LARGE
   # 2 = ADVERTISE_FAILED_TOO_MANY_ADVERTISERS
   # 3 = ADVERTISE_FAILED_ALREADY_STARTED
   # 4 = ADVERTISE_FAILED_INTERNAL_ERROR
   ```

2. **Stop other BLE advertising apps:**
   - Close other apps using BLE advertising
   - Reboot device

3. **Simplify advertise data:**
   - Remove device name temporarily
   - Try with just service UUID

4. **Reset Bluetooth:**
   ```bash
   adb shell pm clear com.android.bluetooth
   # Reboot
   ```

#### ❌ Watch doesn't receive notifications

**Symptoms:**
- Phone sends notifications (logcat confirms)
- Watch connected (status shows "Connected")
- But notifications don't appear

**Solutions:**
1. **Check write callback:**
   ```bash
   # Watch logcat
   adb logcat | grep "onCharacteristicWriteRequest"
   ```

2. **Verify data is received:**
   - Should see "Characteristic write request" log
   - Should see byte count

3. **Check JSON deserialization:**
   ```bash
   adb logcat | grep "fromBytes"
   ```
   - If deserialization fails, will see error

4. **Test with nRF Connect:**
   - Manually write test JSON to characteristic
   - If this works, issue is on phone side

#### ❌ Watch doesn't vibrate

**Symptoms:**
- Notifications appear on watch
- But no vibration

**Solutions:**
1. **Check vibration permission:**
   ```xml
   <uses-permission android:name="android.permission.VIBRATE" />
   ```

2. **Verify vibrator is working:**
   - Test with other apps (alarm, keyboard)

3. **Check vibration code:**
   ```bash
   adb logcat | grep "vibrate"
   ```

4. **Enable vibration in settings:**
   - Some devices have vibration disabled globally

### Connection Issues

#### ❌ Connection drops frequently

**Symptoms:**
- Connects successfully
- Then disconnects after a few seconds/minutes
- Doesn't reconnect automatically

**Solutions:**
1. **Reduce distance between devices:**
   - Keep within 3-5 meters during testing

2. **Reduce interference:**
   - Turn off WiFi temporarily
   - Move away from other BLE/WiFi devices
   - Avoid microwave ovens, wireless routers

3. **Disable battery optimization:**
   - Both devices
   - Settings → Apps → Battery → Don't optimize

4. **Keep apps in foreground:**
   - Android aggressive battery management can kill BLE

5. **Check connection interval:**
   - Can't be changed easily in MVP
   - Future: use connection parameter update

6. **Monitor connection state:**
   ```bash
   adb shell dumpsys bluetooth_manager | grep -A 20 "BLE_Watch"
   ```

#### ❌ Can't reconnect after disconnection

**Symptoms:**
- Connection lost
- Tap "Reconnect" on phone
- Doesn't find or connect to watch

**Solutions:**
1. **Restart watch server:**
   - Stop and start server on watch

2. **Wait a few seconds:**
   - BLE stack may need time to clean up

3. **Force close and restart phone app:**
   ```bash
   adb shell am force-stop com.blesync.phone
   ```

4. **Clear Bluetooth cache:**
   ```bash
   # Phone
   adb shell pm clear com.android.bluetooth
   # Reboot
   ```

### Data Issues

#### ❌ Notification text is corrupted

**Symptoms:**
- Notifications appear but text is garbled
- Strange characters

**Solutions:**
1. **Verify UTF-8 encoding:**
   - Both apps must use `Charsets.UTF_8`

2. **Check JSON is valid:**
   ```bash
   # Phone logcat - look for JSON being sent
   adb logcat | grep "toJson"
   ```

3. **Test with ASCII-only text:**
   - If this works, issue is encoding

#### ❌ Long notifications not showing

**Symptoms:**
- Short notifications work
- Long notifications don't appear

**Solutions:**
1. **Check payload size:**
   - Max 512 bytes
   - Notifications should be truncated to 200 chars

2. **Verify truncation logic:**
   ```kotlin
   fun String.truncate(maxLength: Int = 200): String {
       return if (this.length > maxLength) {
           this.substring(0, maxLength - 3) + "..."
       } else {
           this
       }
   }
   ```

3. **Test with gradual increase:**
   - 50 chars → works?
   - 100 chars → works?
   - 200 chars → works?

### Performance Issues

#### ❌ Notifications delayed

**Symptoms:**
- Notifications take several seconds to appear on watch
- Noticeable lag

**Solutions:**
1. **Check queue size:**
   - If many queued, will send with 1s delay between each

2. **Verify connection is established:**
   - Disconnected mode queues all notifications

3. **Reduce notification frequency:**
   - Sending too fast can overwhelm BLE stack

4. **Check BLE bandwidth:**
   - BLE Low Energy is not high-speed
   - ~1 notification/second is normal

#### ❌ High battery drain

**Symptoms:**
- Battery drains quickly on either device
- Especially phone

**Solutions:**
1. **Check scan mode:**
   - Should use `SCAN_MODE_BALANCED`
   - Not `SCAN_MODE_LOW_LATENCY`

2. **Don't scan continuously:**
   - Scan timeout should be 10s
   - Don't restart scan in loop

3. **Use connection mode appropriately:**
   - `autoConnect=false` for faster connection
   - `autoConnect=true` for lower power (but slower)

4. **Optimize advertise settings:**
   - `ADVERTISE_MODE_BALANCED` (not LOW_LATENCY)
   - `ADVERTISE_TX_POWER_MEDIUM` (not HIGH)

### Development Issues

#### ❌ Build fails in Android Studio

**Symptoms:**
- Gradle sync fails
- Can't build APK

**Solutions:**
1. **Sync Gradle:**
   - File → Sync Project with Gradle Files

2. **Invalidate caches:**
   - File → Invalidate Caches / Restart

3. **Check Gradle version:**
   - Should be 8.2+

4. **Update dependencies:**
   - Check for dependency version conflicts

5. **Clean and rebuild:**
   ```bash
   ./gradlew clean build
   ```

### Still Having Issues?

1. **Enable verbose logging:**
   ```bash
   # Phone
   adb shell setprop log.tag.BleClientManager VERBOSE
   adb shell setprop log.tag.NotificationCapture VERBOSE
   
   # Watch
   adb shell setprop log.tag.BleServerManager VERBOSE
   ```

2. **Capture full logcat:**
   ```bash
   adb logcat > debug.log
   # Reproduce issue
   # Ctrl+C to stop
   # Review debug.log
   ```

3. **Use BLE analyzer:**
   - Install nRF Connect on a third device
   - Scan and analyze BLE traffic
   - Verify UUIDs, characteristics, data

4. **Check device compatibility:**
   - Some devices have buggy BLE implementations
   - Test on different hardware if possible

5. **Review code:**
   - Double-check UUIDs match exactly
   - Verify permissions in manifest
   - Check runtime permission grants

---

**Last Updated:** March 13, 2026  
**Version:** 1.0
