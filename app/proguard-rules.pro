# Domolux Smart Panel ProGuard / R8 Rules

# Keep only the narrowly scoped WebView JavaScript bridge methods
-keepclassmembers class com.example.webview.DomoluxJsBridge {
    @android.webkit.JavascriptInterface public *;
}

# Preserve line numbers for anonymized crash diagnostics
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
