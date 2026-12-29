# Keep kotlinx.serialization generated serializers for local SQLite & JSON backup models
-keepattributes *Annotation*, InnerClasses, Signature
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.workup.app.domain.**$$serializer { *; }
-keepclassmembers class com.workup.app.domain.** {
    *** Companion;
}
-keepclasseswithmembers class com.workup.app.domain.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclassmembers enum com.workup.app.domain.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Keep Room & WorkManager generated database implementations (prevents WorkDatabase_Impl.<init> NoSuchMethodException under R8)
-keep class * extends androidx.room.RoomDatabase {
    <init>();
}
-keep class androidx.work.impl.WorkDatabase_Impl {
    <init>();
    *;
}
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
