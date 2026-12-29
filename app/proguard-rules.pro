# Keep kotlinx.serialization generated serializers for local SQLite & JSON backup models
-keepattributes *Annotation*, InnerClasses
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
