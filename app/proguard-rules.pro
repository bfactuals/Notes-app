# Veil Notes - R8 rules for the release build.
# Goal: shrink + obfuscate safely. Everything created by reflection, JNI or the
# Android framework by name must survive R8.

# --- Readable crash reports --------------------------------------------------
# Keep line numbers so release stack traces can be decoded with the mapping.txt
# that CI uploads as a workflow artifact (r8-mapping-v<version>), not to the public release.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod,Exceptions

# NOTE: -repackageclasses and -allowaccessmodification were removed on purpose.
# They move every class into one package and widen access, which can break
# reflection/JNI lookups and cause IllegalAccessError/VerifyError at launch on
# some ART versions. The size saving is tiny.

# Strip verbose/debug/info logs only. Keep Log.w / Log.e so crashes stay diagnosable.
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}

# --- @Keep ------------------------------------------------------------------
-keep class androidx.annotation.Keep
-keep @androidx.annotation.Keep class * { *; }
-keepclasseswithmembers class * { @androidx.annotation.Keep <methods>; }
-keepclasseswithmembers class * { @androidx.annotation.Keep <fields>; }

# --- App entry points (created by the framework by class name) --------------
-keep class com.example.MainActivity { <init>(); }
-keep class com.example.ShareToVeilActivity { <init>(); }
-keep class * extends android.content.BroadcastReceiver { <init>(); }
-keep class * extends android.app.Service { <init>(); }

# --- ViewModels (created via reflection by ViewModelProvider) ---------------
-keep class * extends androidx.lifecycle.ViewModel { <init>(...); }
-keep class com.example.viewmodel.VeilViewModel { <init>(android.app.Application); }

# --- Room --------------------------------------------------------------------
# Room loads <Database>_Impl by name: keep database, DAO, entity and generated code.
-keep class * extends androidx.room.RoomDatabase { *; }
-keep class com.example.data.VeilDatabase { *; }
-keep class com.example.data.VeilDatabase_Impl { *; }
-keep class com.example.data.NoteEntity { *; }
-keep interface com.example.data.NoteDao { *; }
-keep class com.example.data.NoteDao_Impl { *; }
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao class * { *; }
-dontwarn androidx.room.paging.**

# --- Coroutines / DataStore --------------------------------------------------
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-keepclassmembers class kotlinx.coroutines.** { volatile <fields>; }
-keep class androidx.datastore.*.** { *; }

# --- App data models (JSON codecs, backup/share/workspace formats) ----------
-keep class com.example.backup.** { *; }
-keep class com.example.share.** { *; }
-keep class com.example.workspace.** { *; }
-keep class com.example.data.VeilBackupCrypto { *; }
-keep class com.example.data.NoteExtrasCodec { *; }
-keep class com.example.data.*Data { *; }
-keep class com.example.data.*Config { *; }
-keep class com.example.data.NoteVersionSnapshot { *; }
-keep class com.example.data.RemoteConfig { *; }
-keep class com.example.data.RemoteVersionInfo { *; }
-keep class com.example.data.CustomLinkItem { *; }

# --- Enums (valueOf/name used when reading saved preferences) ---------------
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# --- JNI: native method owners must keep their names ------------------------
-keepclasseswithmembernames,includedescriptorclasses class * { native <methods>; }

# --- WorkManager (workers are created by class name) ------------------------
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class androidx.work.** { *; }
-keep class * extends androidx.startup.Initializer { <init>(); }

# --- Biometric (AndroidKeyStore/JCA classes are framework classes, never shrunk) --------------------------------------------
-keep class androidx.biometric.** { *; }
-dontwarn androidx.biometric.**

# --- ML Kit (text recognition + bundled barcode scanning) -------------------
-keep class com.google.mlkit.** { *; }
-keep class com.google.android.gms.internal.mlkit_** { *; }
-keep class com.google.android.libraries.barhopper.** { *; }
-keep class com.google.android.libraries.vision.** { *; }
-keep class com.google.photos.vision.barhopper.** { *; }
-dontwarn com.google.mlkit.**
-dontwarn com.google.android.gms.**

# --- ZXing -------------------------------------------------------------------
-keep class com.google.zxing.** { *; }
-dontwarn com.google.zxing.**

# --- Coil / OkHttp (pulled in by coil-compose) ------------------------------
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# --- Parcelable / Serializable ----------------------------------------------
-keepclassmembers class * implements android.os.Parcelable {
    public static final ** CREATOR;
}
-keepclassmembers class * implements java.io.Serializable {
    static final long serialVersionUID;
    private static final java.io.ObjectStreamField[] serialPersistentFields;
    private void writeObject(java.io.ObjectOutputStream);
    private void readObject(java.io.ObjectInputStream);
    java.lang.Object writeReplace();
    java.lang.Object readResolve();
}

# --- Misc annotation-only deps ----------------------------------------------
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**
-dontwarn org.jetbrains.annotations.**
