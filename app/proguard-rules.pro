# Keep Room entities, DAOs, and migrations
-keep class io.aravind9643.medtrack.data.local.** { *; }
-keep class io.aravind9643.medtrack.data.model.** { *; }

# Keep BroadcastReceivers and Glance widget receivers
-keep class io.aravind9643.medtrack.notifications.** { *; }
-keep class io.aravind9643.medtrack.widget.** { *; }

# Keep Biometric callbacks intact under R8
-keep class androidx.biometric.** { *; }
-dontwarn androidx.biometric.**

# Keep Glance protobuf/runtime classes
-keep class androidx.glance.** { *; }
