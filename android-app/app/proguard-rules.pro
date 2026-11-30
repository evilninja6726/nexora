# Keep Kotlinx Serialization generated serializers
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.nexora.controller.**$$serializer { *; }
-keepclassmembers class com.nexora.controller.** {
    *** Companion;
}
-keepclasseswithmembers class com.nexora.controller.** {
    kotlinx.serialization.KSerializer serializer(...);
}
