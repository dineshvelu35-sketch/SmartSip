# SmartSip release ProGuard / R8 rules.
# See https://developer.android.com/build/shrink-code

# Keep Room entities & DAOs (annotation-processed, but keep names for schema safety)
-keep class com.smartsip.dailygk.data.local.entity.** { *; }

# Kotlinx serialization: keep serializer() methods and @Serializable classes
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class com.smartsip.dailygk.data.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.smartsip.dailygk.**$$serializer { *; }
-keepclassmembers class com.smartsip.dailygk.** {
    *** Companion;
}

# Glance widgets
-keep class com.smartsip.dailygk.widget.** { *; }

# WorkManager workers (constructed via reflection by WorkManager)
-keep class com.smartsip.dailygk.notifications.** { *; }
