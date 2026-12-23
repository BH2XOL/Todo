# Keep domain models and serialization helpers if needed
-keep class com.bh2xol.todo.core.model.** { *; }

# Keep @JavascriptInterface methods for Interface B plugin WebView bridge under R8
-keepattributes *Annotation*
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-keep class com.bh2xol.todo.feature.settings.PluginReadOnlyBridge { *; }
