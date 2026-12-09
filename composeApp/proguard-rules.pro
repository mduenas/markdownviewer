# Crashlytics: preserve source file names and line numbers for stack traces
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.markduenas.markdownviewer.**$$serializer { *; }
-keepclassmembers class com.markduenas.markdownviewer.** {
    *** Companion;
}
-keepclasseswithmembers class com.markduenas.markdownviewer.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Android WebView JavaScript bridges (used by compose-webview-multiplatform)
-keepattributes JavascriptInterface
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
