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

# Model, Enum, JSON & Store/Sync
-keep class id.eparkir.rayns.model.** { *; }
-keep class id.eparkir.rayns.keluar.model.** { *; }
-keep class id.eparkir.rayns.masuk.model.** { *; }
-keep class id.eparkir.rayns.pembayaran.** { *; }
-keep class id.eparkir.rayns.perangkat.model.** { *; }
-keep class id.eparkir.rayns.tarif.model.** { *; }
-keep class id.eparkir.rayns.template.ItemTemplateStruk { *; }
-keep class id.eparkir.rayns.template.DataStrukKeluar { *; }
-keep class id.eparkir.rayns.template.CustomTemplateStruk { *; }

-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Printer, Storage & Client Sync
-keep class id.eparkir.rayns.printer.** { *; }
-keep class id.eparkir.rayns.perangkat.config.** { *; }
-keep class id.eparkir.rayns.storage.** { *; }
-keep class id.eparkir.rayns.keluar.config.** { *; }
-keep class id.eparkir.rayns.masuk.config.** { *; }
-keep class id.eparkir.rayns.tarif.config.** { *; }
-keep class id.eparkir.rayns.template.TemplateDbSyncClient { *; }
-keep class id.eparkir.rayns.pembayaran.RiwayatTransaksiDbSync { *; }

# Entry points dari Manifest / JSON
-keep public class * extends android.app.Activity
-keep class org.json.** { *; }
-dontwarn org.json.**
