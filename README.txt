AppHideR V.1.0 - Android 5.0+ (minSdk 21)
BUILD : open this folder in Android Studio -> Sync -> Build > Build APK(s), or push to GitHub (Actions builds the APK).
Hide  : NO ROOT - make AppHideR device owner once over ADB (guide in Settings > Hide engine):
        adb shell dpm set-device-owner com.abangr.apphider/.AdminReceiver
        Root (Magisk) still works as a fallback.
Lock  : Settings > set PIN/Password/Pattern, then enable Accessibility service "AppHideR".
Private area (Private Apps, Notifications, Vault) opens with the same PIN/Password/Pattern.
Notif : enable Notification access for AppHideR (notifications of hidden apps are removed and kept in the Notifications tab).
