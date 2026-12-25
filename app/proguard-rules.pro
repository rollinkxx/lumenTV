# R8 keeps the reflection-free catalog and device marker models alive through
# their generated serializers; these rules also cover generic serialization
# entry points.
-keepattributes Signature,InnerClasses,EnclosingMethod,*Annotation*

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keep,includedescriptorclasses class com.rollinkxx.lumentv.data.**$$serializer { *; }
-keepclassmembers class com.rollinkxx.lumentv.data.** {
    *** Companion;
}
-keepclasseswithmembers class com.rollinkxx.lumentv.data.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keep class androidx.media3.ui.PlayerView { *; }
-dontwarn org.checkerframework.**
-dontwarn javax.annotation.**
