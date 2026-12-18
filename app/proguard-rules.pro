# Keep ONNX Runtime and bundled SQLite JNI entrypoints
-keep class ai.onnxruntime.** { *; }
-dontwarn ai.onnxruntime.**
-keep class androidx.sqlite.driver.bundled.** { *; }

# Keep WorkManager worker and system components instantiated via reflection
-keep class com.example.shotbrain.data.worker.ScreenshotIndexWorker { *; }
-keep class com.example.shotbrain.system.** { *; }

# Keep kotlinx.serialization models & Navigation 3 NavKey routes
-keepattributes *Annotation*, InnerClasses
-keep class com.example.shotbrain.navigation.** { *; }
-keep class com.example.shotbrain.domain.model.** { *; }
-keep class com.example.shotbrain.domain.update.** { *; }
-keep class com.example.shotbrain.data.backup.** { *; }
-keep class com.example.shotbrain.data.update.** { *; }

# Strip debug logs in release to protect OCR text and credentials
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}
