# ServerPulse ProGuard / R8 keep rules

# Keep data models
-keep class dev.serverpulse.app.data.** { *; }

# Keep WorkManager worker constructors
-keep class dev.serverpulse.app.worker.** { *; }

# Keep AppWidget receiver
-keep class dev.serverpulse.app.widget.** { *; }

# Keep org.json (part of Android SDK, guard against warnings)
-dontwarn org.json.**

# Preserve source file & line numbers for crash stack traces
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
