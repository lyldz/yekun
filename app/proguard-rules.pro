# Room
-keep class * extends androidx.room.RoomDatabase { *; }
-dontwarn androidx.room.paging.**

# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses, Signature
-keep,includedescriptorclasses class com.lyldz.yekun.data.backup.**$$serializer { *; }
-keepclassmembers class com.lyldz.yekun.data.backup.** {
    *** Companion;
}
-keepclasseswithmembers class com.lyldz.yekun.data.backup.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep @kotlinx.serialization.Serializable class com.lyldz.yekun.data.backup.** { *; }
-keep,includedescriptorclasses class com.lyldz.yekun.data.update.**$$serializer { *; }
-keepclassmembers class com.lyldz.yekun.data.update.** {
    *** Companion;
}
-keepclasseswithmembers class com.lyldz.yekun.data.update.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep @kotlinx.serialization.Serializable class com.lyldz.yekun.data.update.** { *; }

# OkHttp / Okio
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
