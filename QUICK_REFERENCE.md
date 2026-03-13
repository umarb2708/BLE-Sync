# BLE Notification Sync - Quick Reference Card

## 🚀 Build & Run (5 Minutes)

### 1. Watch App (Start Here)
```bash
cd "BLE Sync/Server"
# Open in Android Studio → Run on watch device
```
✅ Should show "Advertising" with orange indicator

### 2. Phone App
```bash
cd "BLE Sync/Client"  
# Open in Android Studio → Run on phone device
```
✅ Should auto-connect and show green indicator

### 3. Test
Phone app → Tap "Send Test Notification"  
✅ Watch vibrates and shows notification

## 📱 App Packages

- **Phone:** `com.blesync.phone`
- **Watch:** `com.blesync.watch`

## 🔐 Permissions Needed

### Phone (Manual Steps)
1. Grant Bluetooth permissions (popup)
2. Tap "Open Notification Settings"
3. Enable "BLE Sync Phone"

### Watch
(All automatic via manifest)

## 🔧 BLE Details

**Service UUID:**  
`00001234-0000-1000-8000-00805f9b34fb`

**Characteristic UUID:**  
`00005678-0000-1000-8000-00805f9b34fb`

**Device Name:**  
`BLE_Watch`

## 📊 Status Indicators

| Color  | Phone State     | Watch State  |
|--------|----------------|--------------|
| 🔴 Red  | Disconnected   | Stopped      |
| 🟠 Orange | Scanning     | Advertising  |
| 🟢 Green | Connected    | Connected    |

## 🐛 Quick Debug

### Phone can't find watch?
```bash
# Watch logcat - should see:
adb logcat -s BleServerManager | grep "advertising"
```

### Notifications not syncing?
```bash
# Phone logcat - should see:
adb logcat -s NotificationCapture | grep "Captured"
```

### Connection drops?
- Move devices closer (< 5 meters)
- Disable battery saver on both
- Keep apps in foreground

## 📝 Logcat Commands

```bash
# Phone - All logs
adb logcat -s BleClientManager NotificationCapture MainActivity

# Watch - All logs
adb logcat -s BleServerManager MainActivity NotificationStore

# BLE only
adb logcat | grep -E "BLE|Bluetooth"

# Clear and follow
adb logcat -c && adb logcat
```

## 🧪 Test Sequence

1. ✅ Watch shows "Advertising"
2. ✅ Phone shows "Connected"
3. ✅ Send test notification → Watch vibrates
4. ✅ Send real notification (WhatsApp/SMS)
5. ✅ Appears on watch with correct details

## 📚 Documentation Quick Links

| Document | Purpose |
|----------|---------|
| [README.md](README.md) | Start here |
| [ARCHITECTURE.md](ARCHITECTURE.md) | System design |
| [TESTING.md](TESTING.md) | Full test plan |
| [TROUBLESHOOTING.md](TROUBLESHOOTING.md) | Fix problems |
| [BLE_PROTOCOL.md](BLE_PROTOCOL.md) | Technical specs |
| [PROJECT_SUMMARY.md](PROJECT_SUMMARY.md) | Complete overview |

## 🎯 Key Files to Check

### Phone App
| File | Purpose |
|------|---------|
| `MainActivity.kt` | UI & permissions |
| `BleClientManager.kt` | BLE connection |
| `NotificationCaptureService.kt` | Capture notifications |
| `NotificationRepository.kt` | Queue management |

### Watch App
| File | Purpose |
|------|---------|
| `MainActivity.kt` | UI & display |
| `BleServerManager.kt` | BLE server |
| `NotificationStore.kt` | Storage |
| `NotificationAdapter.kt` | List display |

## 🔥 Common Issues & Fixes

| Problem | Quick Fix |
|---------|-----------|
| Phone can't find watch | Restart watch server |
| No notifications captured | Enable notification access |
| Connection drops | Move devices closer |
| Won't build | Gradle sync + clean rebuild |
| App crashes | Check logcat, verify permissions |

## ⚡ ADB Quick Commands

```bash
# Force stop apps
adb shell am force-stop com.blesync.phone
adb shell am force-stop com.blesync.watch

# Check if apps are installed
adb shell pm list packages | grep blesync

# Grant notification permission (phone)
adb shell cmd notification allow_listener com.blesync.phone/com.blesync.phone.NotificationCaptureService

# Send test notification (phone)
adb shell cmd notification post -t "Test" tag "Test message"
```

## 📐 Architecture at a Glance

```
Phone (Central)          BLE          Watch (Peripheral)
     │                    │                   │
     ├── Capture notifications                │
     ├── Serialize to JSON                    │
     ├── Scan for "BLE_Watch" ────────────────┤
     ├── Connect to GATT server ──────────────┤
     ├── Write to characteristic ─────────────┤
     │                                         ├── Receive write
     │                                         ├── Deserialize JSON
     │                                         ├── Store notification
     │                                         ├── Update UI
     │                                         └── Vibrate
```

## 💾 Data Flow

```
System Notification → NotificationCaptureService → NotificationPayload
                                                           ↓
                                               NotificationRepository
                                                           ↓
                                                  BleClientManager
                                                           ↓
                                                   JSON → bytes
                                                           ↓
                                                    BLE WRITE
                                                           ↓
                                                  BleServerManager
                                                           ↓
                                                   bytes → JSON
                                                           ↓
                                               NotificationPayload
                                                           ↓
                                                  NotificationStore
                                                           ↓
                                                    Watch UI + Vibrate
```

## 🎓 Learning Path

1. **Start:** Read README.md (10 min)
2. **Understand:** Read ARCHITECTURE.md (20 min)
3. **Build:** Follow Quick Start above (30 min)
4. **Test:** Follow TESTING.md phases (2 hours)
5. **Debug:** Use TROUBLESHOOTING.md as needed
6. **Deep Dive:** Study code in key files

## 🏁 Success Checklist

- [ ] Both apps build without errors
- [ ] Watch advertises successfully  
- [ ] Phone connects automatically
- [ ] Test notification sends and appears
- [ ] Real notification syncs correctly
- [ ] Works after disconnect/reconnect
- [ ] No crashes during testing

## 📈 Performance Expectations

| Metric | Expected |
|--------|----------|
| Scan time | < 10 seconds |
| Connection time | < 5 seconds |
| Notification latency | < 1 second |
| Throughput | ~1 per second |
| Battery drain | ~2-3% per hour |

## 🆘 Emergency Troubleshooting

If nothing works:
1. Restart both devices
2. Uninstall both apps
3. Rebuild from clean state
4. Check Bluetooth is enabled
5. Verify BLE is supported
6. Review full logcat output
7. Test with nRF Connect

## 🎉 You're Ready!

**Time to build:** ~30 minutes  
**Time to test:** ~2 hours  
**Total time:** ~2.5 hours

Good luck! 🚀

---

**Quick Reference v1.0** | Last Updated: March 13, 2026
