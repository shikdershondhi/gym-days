# Application-specific rules for release builds (R8 full mode).

# kotlinx.serialization: keep generated serializers and companions of @Serializable classes.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.gymdays.app.**$$serializer { *; }
-keepclassmembers class com.gymdays.app.** {
    *** Companion;
}
-keepclasseswithmembers class com.gymdays.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Room: entities, DAOs and the database are resolved by generated code; keep the annotated types.
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-keep @androidx.room.Dao interface *

# android-youtube-player: the player talks to the IFrame page through a WebView JavascriptInterface.
-keep class com.pierfrancescosoffritti.androidyoutubeplayer.** { *; }
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
