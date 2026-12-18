# Keep JavascriptInterface bridge methods in Release builds (R8)
-keepattributes JavascriptInterface
-keepclassmembers class com.starcast.app.MainActivity$StarcastBridge {
    @android.webkit.JavascriptInterface <methods>;
}
