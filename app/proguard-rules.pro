# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# If your project uses WebView with JS, uncomment the following
# and specify the fully qualified class name to the JavaScript interface
# class:
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}

# Preserve line numbers for readable release crash stack traces while hiding source filenames.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Preserve BuildConfig fields referenced by cache validation & metadata.
-keep class com.sc.BuildConfig { *; }

# Keep enum helper methods used by valueOf/entries serialization in settings & saves.
-keepclassmembers enum com.sc.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Keep Service / Activity / TileService entry points declared in AndroidManifest.xml.
-keep public class * extends android.app.Activity
-keep public class * extends android.app.Service
-keep public class * extends android.service.quicksettings.TileService

# Avoid warnings from optional/unused annotation stubs on Android 7+.
-dontwarn org.xmlpull.v1.**

# ML Kit Digital Ink Recognition (local on-device English handwriting engine)
-keep class com.google.mlkit.** { *; }
-dontwarn com.google.mlkit.**
-keep class com.google.android.gms.internal.mlkit_common.** { *; }
-dontwarn com.google.android.gms.internal.mlkit_common.**
-keepclasseswithmembernames class * {
    native <methods>;
}
-keepclassmembers public class * implements android.os.Parcelable {
    public static final android.os.Parcelable$Creator CREATOR;
}
