# Keep data models parsed by Gson
-keepclassmembers class com.arun.kith.data.model.** { *; }
-keepclassmembers class com.arun.kith.update.ReleaseManifest { *; }
-keepclassmembers class com.arun.kith.crypto.SnapManifest { *; }

# Keep Drive REST DTO fields stable; Gson maps them by name.
-keepclassmembers class com.arun.kith.data.drive.** { *; }
