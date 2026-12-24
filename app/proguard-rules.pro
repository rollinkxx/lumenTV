# R8 keeps the reflection-free catalog model alive through its generated
# serializers; these rules also cover generic serialization entry points.
-keepattributes Signature,InnerClasses,EnclosingMethod,*Annotation*

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keep,includedescriptorclasses class com.rollinkxx.lumentv.data.model.**$$serializer { *; }
-keepclassmembers class com.rollinkxx.lumentv.data.model.** {
    *** Companion;
}
-keepclasseswithmembers class com.rollinkxx.lumentv.data.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keep class androidx.media3.ui.PlayerView { *; }
-dontwarn org.checkerframework.**
-dontwarn javax.annotation.**
