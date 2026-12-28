# Keep kotlinx.serialization serializers for backup models
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.keesedip.cartsmart.domain.model.**$$serializer { *; }
-keepclassmembers class com.keesedip.cartsmart.domain.model.** {
    *** Companion;
}
-keepclasseswithmembers class com.keesedip.cartsmart.domain.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}
