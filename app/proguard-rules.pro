# Reglas para el build release (R8). Retrofit, OkHttp y Hilt traen sus propias reglas.

# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.javn.carwash.**$$serializer { *; }
-keepclassmembers class com.javn.carwash.** {
    *** Companion;
}
-keepclasseswithmembers class com.javn.carwash.** {
    kotlinx.serialization.KSerializer serializer(...);
}
