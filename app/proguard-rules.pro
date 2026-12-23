# JavaScript bridge used by the YouTube player page.
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers @kotlinx.serialization.Serializable class ** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
# Short names make the app much smaller. Each release has a mapping.txt that turns a crash report back into real names.
-repackageclasses ''
-allowaccessmodification
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
# Google's logging parts are left out (see build.gradle.kts).
-dontwarn com.google.mlkit.**
-dontwarn com.google.android.datatransport.**
# The native part of the voice engine finds its Java classes by name.
-keep class ai.onnxruntime.** { *; }
-dontwarn ai.onnxruntime.**
