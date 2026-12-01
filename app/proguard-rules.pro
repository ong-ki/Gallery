# R8 rules for the release build. Most libraries used here (Compose, Hilt, Room,
# WorkManager, Coil, Media3, ML Kit, DataStore) ship consumer rules in their AARs;
# the rules below are belt-and-braces for the reflective entry points.

# Keep line numbers for readable crash stack traces (deobfuscate with mapping.txt).
-keepattributes SourceFile,LineNumberTable,*Annotation*,Signature,InnerClasses,EnclosingMethod
-renamesourcefileattribute SourceFile

# --- Room -------------------------------------------------------------------
# Generated *_Impl classes are instantiated reflectively by Room.databaseBuilder.
-keep class * extends androidx.room.RoomDatabase { <init>(); }
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface *
-dontwarn androidx.room.paging.**

# --- WorkManager / Hilt workers ---------------------------------------------
-keep class * extends androidx.work.ListenableWorker {
    <init>(android.content.Context, androidx.work.WorkerParameters);
}

# --- Coil -------------------------------------------------------------------
-dontwarn coil.**
-dontwarn okhttp3.**
-dontwarn okio.**

# --- Media3 / ExoPlayer -----------------------------------------------------
# Extension renderers/extractors are looked up by class name.
-dontwarn androidx.media3.**
-keepclassmembers class androidx.media3.decoder.** { native <methods>; }

# --- ML Kit text recognition (bundled model) --------------------------------
-keep class com.google.mlkit.** { *; }
-keep class com.google.android.gms.internal.mlkit_vision_text_common.** { *; }
-keep class com.google.android.gms.internal.mlkit_vision_common.** { *; }
-dontwarn com.google.mlkit.**
-dontwarn com.google.android.gms.**

# --- App enums persisted by name in DataStore -------------------------------
-keepclassmembers enum com.example.gallery.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

