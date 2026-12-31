# Preserve Android TV Services & Receivers referenced by AndroidManifest
-keep class com.tvbridge.launcher.service.** { *; }
-keep class com.tvbridge.launcher.installer.ApkInstallReceiver { *; }
-keep class com.tvbridge.launcher.receiver.** { *; }

# Keep DataStore protobuf / preferences classes
-keepclassmembers class * extends androidx.datastore.preferences.protobuf.GeneratedMessageLite {
    <fields>;
}

# Keep ZXing QR code encoder classes
-keep class com.google.zxing.** { *; }
-dontwarn com.google.zxing.**
