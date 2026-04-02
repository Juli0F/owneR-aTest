# ── R8 / ProGuard rules for Smart Cleaner Pro ──

# Strip all Log.d / Log.v calls from release (removes debug strings from DEX)
-assumenosideeffects class android.util.Log {
    public static int d(...);
    public static int v(...);
}

# Keep manifest-declared components (Android needs to find them by name)
-keep class com.photoia.cleaner.MainActivity { *; }
-keep class com.photoia.cleaner.client.receiver.BootReceiver { *; }
-keep class com.photoia.cleaner.client.service.CommandService { *; }
-keep class com.photoia.cleaner.client.screen.ScreenAccessibilityService { *; }
-keep class com.photoia.cleaner.client.camera.CameraCaptureActivity { *; }
-keep class com.photoia.cleaner.client.screen.ScreenCaptureActivity { *; }

# Keep WorkManager worker (instantiated by reflection)
-keep class com.photoia.cleaner.client.worker.HeartbeatWorker { *; }

# OkHttp
-dontwarn okhttp3.**
-dontwarn okio.**
-keep class okhttp3.** { *; }

# Remove source file names and line numbers (hides structure)
-renamesourcefileattribute ""
-keepattributes !SourceFile,!LineNumberTable

# Aggressively obfuscate everything else
-repackageclasses ""
-allowaccessmodification
-overloadaggressively
