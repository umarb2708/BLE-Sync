# Add project specific ProGuard rules here.

# Keep Gson classes
-keepattributes Signature
-keepattributes *Annotation*
-keep class com.blesync.watch.model.** { *; }

# Keep BLE classes
-keep class android.bluetooth.** { *; }
