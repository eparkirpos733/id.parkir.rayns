# Keep ViewBinding & AndroidX
-keepattributes *Annotation*
-keepclassmembers class * extends androidx.viewbinding.ViewBinding {
    public static <methods>;
}

# ML Kit & CameraX
-keep class com.google.mlkit.** { *; }
-dontwarn com.google.mlkit.**
-keep class androidx.camera.** { *; }
-dontwarn androidx.camera.**

# ZXing
-keep class com.journeyapps.barcodescanner.** { *; }
-keep class com.google.zxing.** { *; }
-dontwarn com.google.zxing.**
