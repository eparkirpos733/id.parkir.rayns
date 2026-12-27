# ==============================================================================
# E-PARKIR (id.eparkir.rayns) - Release R8 / ProGuard Rules
# ==============================================================================

-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod,SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# ViewBinding
-keepclassmembers class * extends androidx.viewbinding.ViewBinding {
    public static <methods>;
}

# ML Kit, CameraX, ZXing
-keep class com.google.mlkit.** { *; }
-dontwarn com.google.mlkit.**
-keep class androidx.camera.** { *; }
-dontwarn androidx.camera.**
-keep class com.journeyapps.barcodescanner.** { *; }
-keep class com.google.zxing.** { *; }
-dontwarn com.google.zxing.**

# Model, Enum & JSON
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Entry points dari Manifest / JSON
-keep public class * extends android.app.Activity
-keep class org.json.** { *; }
-dontwarn org.json.**
