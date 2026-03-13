# BLE Notification Sync

A two-part Android application system that syncs notifications from an Android 14 phone to a FireBoltt Click watch (Android 8) using Bluetooth Low Energy (BLE).

## 📱 Overview

This system allows you to:
- Capture notifications from your Android phone
- Send them to your smartwatch via BLE
- View notifications on your watch in real-time
- No internet or cloud required
- Works completely offline

## 🏗️ Architecture

```
┌─────────────────────────┐         BLE           ┌─────────────────────────┐
│   Android Phone (14)    │◄─────────────────────►│  FireBoltt Watch (8)    │
│   BLE Central/Client    │                       │  BLE Peripheral/Server  │
└─────────────────────────┘                       └─────────────────────────┘
```

**Phone App (Client/):**
- Captures system notifications
- Acts as BLE Central/Client
- Scans and connects to watch
- Sends notification data via GATT characteristic

**Watch App (Server/):**
- Acts as BLE Peripheral/Server
- Advertises and accepts connections
- Receives notification data
- Displays notifications with vibration

## ✨ Features

### Phone App
- ✅ Captures all system notifications
- ✅ Filters out silent/low-priority notifications
- ✅ Automatically connects to watch
- ✅ Queues notifications when disconnected
- ✅ Manual reconnection
- ✅ Test notification sender
- ✅ Debug logging
- ✅ Permission management

### Watch App
- ✅ BLE GATT server
- ✅ Receives notification data
- ✅ Displays in scrollable list
- ✅ Vibration on new notification
- ✅ Relative timestamps
- ✅ Stores last 20 notifications
- ✅ Clear all function

## 🚀 Quick Start

### Prerequisites
- Android Studio (latest version)
- Android phone running Android 12+ (tested on Android 14)
- Android watch/device running Android 8+
- Both devices must support BLE

### 1. Clone/Download Project
```bash
cd "BLE Sync"
```

### 2. Build Watch App First
```bash
cd Server
# Open in Android Studio
# File → Sync Project with Gradle Files
# Connect watch via USB/WiFi ADB
# Click Run ▶️
```

### 3. Build Phone App
```bash
cd Client
# Open in Android Studio (new window)
# File → Sync Project with Gradle Files
# Connect phone via USB
# Click Run ▶️
```

### 4. Grant Permissions
**On Phone:**
- Grant Bluetooth permissions when prompted
- Tap "Open Notification Settings"
- Enable notification access for "BLE Sync Phone"

**On Watch:**
- No additional permissions needed (declared in manifest)

### 5. Test Connection
1. Watch app should show "Advertising" status (orange)
2. Phone app should scan and connect automatically
3. Phone app should show "Connected to BLE_Watch" (green)
4. Tap "Send Test Notification" on phone
5. Watch should vibrate and display test notification

✅ **You're all set!** Send yourself a real notification to test.

## 📖 Documentation

- **[ARCHITECTURE.md](ARCHITECTURE.md)** - Detailed architecture, data flow, protocols
- **[TESTING.md](TESTING.md)** - Comprehensive testing plan and procedures
- **Project Structure** - See below

## 📁 Project Structure

```
BLE Sync/
├── ARCHITECTURE.md          # System architecture documentation
├── TESTING.md              # Testing plan and procedures
├── README.md               # This file
│
├── Client/                 # Phone App (BLE Central)
│   ├── app/
│   │   ├── src/main/
│   │   │   ├── java/com/blesync/phone/
│   │   │   │   ├── MainActivity.kt
│   │   │   │   ├── NotificationCaptureService.kt
│   │   │   │   ├── ble/
│   │   │   │   │   └── BleClientManager.kt
│   │   │   │   ├── model/
│   │   │   │   │   └── NotificationPayload.kt
│   │   │   │   ├── repository/
│   │   │   │   │   └── NotificationRepository.kt
│   │   │   │   └── util/
│   │   │   │       └── BleConstants.kt
│   │   │   ├── res/
│   │   │   │   └── layout/
│   │   │   │       └── activity_main.xml
│   │   │   └── AndroidManifest.xml
│   │   └── build.gradle.kts
│   └── settings.gradle.kts
│
└── Server/                 # Watch App (BLE Peripheral)
    ├── app/
    │   ├── src/main/
    │   │   ├── java/com/blesync/watch/
    │   │   │   ├── MainActivity.kt
    │   │   │   ├── NotificationAdapter.kt
    │   │   │   ├── ble/
    │   │   │   │   └── BleServerManager.kt
    │   │   │   ├── model/
    │   │   │   │   └── NotificationPayload.kt
    │   │   │   ├── repository/
    │   │   │   │   └── NotificationStore.kt
    │   │   │   └── util/
    │   │   │       └── BleConstants.kt
    │   │   ├── res/
    │   │   │   └── layout/
    │   │   │       ├── activity_main.xml
    │   │   │       └── item_notification.xml
    │   │   └── AndroidManifest.xml
    │   └── build.gradle.kts
    └── settings.gradle.kts
```

## 🔧 Technical Details

### BLE Protocol
- **Service UUID:** `00001234-0000-1000-8000-00805f9b34fb`
- **Characteristic UUID:** `00005678-0000-1000-8000-00805f9b34fb`
- **Characteristic Properties:** WRITE, READ
- **Max Payload:** 512 bytes
- **Data Format:** JSON

### Data Model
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

### Permissions
**Phone (Android 14):**
- `BLUETOOTH_SCAN` (neverForLocation flag)
- `BLUETOOTH_CONNECT`
- `POST_NOTIFICATIONS` (Android 13+)
- Notification Listener Access (via Settings)

**Watch (Android 8):**
- `BLUETOOTH`
- `BLUETOOTH_ADMIN`
- `VIBRATE`

## 🧪 Testing

See **[TESTING.md](TESTING.md)** for comprehensive testing procedures.

Quick test:
```bash
# Watch logs
adb logcat -s BleServerManager MainActivity

# Phone logs
adb logcat -s BleClientManager NotificationCapture MainActivity
```

## 🐛 Troubleshooting

### Phone can't find watch
- Ensure watch app shows "Advertising" status
- Verify Bluetooth is enabled on both devices
- Try "Reconnect" button on phone
- Check logcat for errors

### Notifications not captured
- Grant notification listener permission
- Disable battery optimization for phone app
- Restart phone app

### Connection keeps dropping
- Move devices closer together
- Disable battery saver mode
- Reduce BLE interference (WiFi, other devices)

## ⚠️ Known Limitations (MVP)

1. **No encryption:** BLE data transmitted in plain text
2. **No persistence:** Notifications lost on app restart
3. **No actions:** Can't reply or dismiss from watch
4. **Single connection:** One phone, one watch
5. **Limited queue:** Max 50 queued notifications on phone
6. **Limited storage:** Max 20 notifications on watch
7. **Text truncation:** Notification text limited to 200 chars

## 🚧 Future Improvements

### Short-term
- [ ] Persistent storage (SQLite/Room)
- [ ] Notification actions (reply, dismiss)
- [ ] User-configurable app filtering
- [ ] Batch transmission
- [ ] Delivery acknowledgments

### Medium-term
- [ ] End-to-end encryption
- [ ] Bidirectional sync
- [ ] Notification grouping
- [ ] Rich notifications (images)
- [ ] Multi-device support

### Long-term
- [ ] Wear OS migration
- [ ] iOS support
- [ ] Cloud backup (optional)
- [ ] Smart replies
- [ ] Machine learning insights

## 🛠️ Development

### Built With
- **Language:** Kotlin
- **Platform:** Android SDK
- **BLE:** Android Bluetooth LE APIs
- **JSON:** Gson
- **Async:** Kotlin Coroutines & Flows
- **UI:** AndroidX, Material Components

### Requirements
- Kotlin 1.9.20+
- Gradle 8.2+
- Android Studio Hedgehog or later
- Phone: minSdk 26, targetSdk 34
- Watch: minSdk 26, targetSdk 26

## 📝 License

This is a personal project. No license specified.

## 👨‍💻 Authors

Created for BLE notification synchronization between Android devices.

## 🤝 Contributing

This is an MVP/prototype. Contributions and improvements are welcome!

Areas for contribution:
- Bug fixes
- Performance optimization
- UI/UX improvements
- Additional features
- Documentation
- Testing

## 📞 Support

For issues or questions:
1. Check **[TESTING.md](TESTING.md)** troubleshooting section
2. Review logcat output
3. Verify permissions and BLE support
4. Test with nRF Connect app

## 🎯 Project Status

**Status:** ✅ MVP Complete  
**Version:** 1.0.0  
**Last Updated:** March 13, 2026

**Next Steps:**
1. Build and test both apps
2. Follow testing plan
3. Gather user feedback
4. Implement improvements

---

**Ready to sync?** Follow the Quick Start guide above! 🚀
