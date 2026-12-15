# Keep kotlinx.serialization classes and generated serializers
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class id.krl.serpong.data.model.**$$serializer { *; }
-keepclassmembers class id.krl.serpong.data.model.** {
    *** Companion;
}
-keepclasseswithmembers class id.krl.serpong.data.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}
