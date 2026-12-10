# Veil Notes ProGuard / R8 Rules
# Strong obfuscation & aggressive shrinking while preserving Room, Biometric, ML Kit & Compose runtime contracts.

-repackageclasses 'o'
-allowaccessmodification
-renamesourcefileattribute SourceFile

# Strip all android.util.Log calls in release builds
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
    public static int i(...);
    public static int w(...);
    public static int e(...);
    public static int wtf(...);
}

# Preserve classes & members annotated with @Keep
-keep class androidx.annotation.Keep
-keep @androidx.annotation.Keep class * { *; }
-keepclasseswithmembers class * {
    @androidx.annotation.Keep <methods>;
}
-keepclasseswithmembers class * {
    @androidx.annotation.Keep <fields>;
}

# Room Database, Entities, DAOs and generated _Impl classes
-keep class * extends androidx.room.RoomDatabase
-keep class * extends androidx.room.RoomDatabase { *; }
-keep class com.example.data.VeilDatabase
-keep class com.example.data.VeilDatabase_Impl { *; }
-keep class com.example.data.NoteEntity { *; }
-keep class com.example.data.NoteDao { *; }
-keep class com.example.data.NoteDao_Impl { *; }
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Coroutines & DataStore
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-keepclassmembers class * {
    @androidx.datastore.core.Serializer *;
}

# Backup (.veilbackup), Share (.veil), PC Workspace & Note Extras models
-keep class com.example.backup.** { *; }
-keep class com.example.share.** { *; }
-keep class com.example.workspace.** { *; }
-keep class com.example.data.VeilBackupCrypto { *; }
-keep class com.example.data.NoteExtrasCodec { *; }
-keep class com.example.data.*Data { *; }
-keep class com.example.data.NoteVersionSnapshot { *; }

# WorkManager workers (DriveBackupWorker instantiated via reflection)
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class * extends androidx.work.CoroutineWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class androidx.work.** { *; }

# AndroidX Biometric
-keep class androidx.biometric.** { *; }
-dontwarn androidx.biometric.**

# Google Play Services Code Scanner & Unbundled ML Kit Text Recognition
-keep class com.google.mlkit.vision.codescanner.** { *; }
-keep class com.google.mlkit.vision.text.** { *; }
-keepclassmembers class * extends com.google.mlkit.** { *; }
-keep class com.google.android.gms.internal.mlkit_** { *; }
-dontwarn com.google.mlkit.**
-dontwarn com.google.android.gms.**

# ZXing QR Code generation
-keep class com.google.zxing.** { *; }
-dontwarn com.google.zxing.**

# Remote config & release update models
-keep class com.example.data.*Config { *; }
-keep class com.example.data.RemoteConfig { *; }
-keep class com.example.data.RemoteVersionInfo { *; }
-keep class com.example.data.CustomLinkItem { *; }

# Parcelable & Serializable types
-keepclassmembers class * implements android.os.Parcelable {
    static ** CREATOR;
}
