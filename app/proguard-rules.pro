# Room entities, DAOs and database
-keep class xyz.x91m0n.oxsong.data.db.** { *; }
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }

# Kotlinx Serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class xyz.x91m0n.oxsong.data.prefs.**$$serializer { *; }
-keep,includedescriptorclasses class xyz.x91m0n.oxsong.domain.shuffle.**$$serializer { *; }
-keep,includedescriptorclasses class xyz.x91m0n.oxsong.data.p2p.**$$serializer { *; }
-keep,includedescriptorclasses class xyz.x91m0n.oxsong.playback.sync.**$$serializer { *; }
-keep class xyz.x91m0n.oxsong.data.prefs.** { *; }
-keep class xyz.x91m0n.oxsong.domain.shuffle.** { *; }
-keep class xyz.x91m0n.oxsong.data.p2p.** { *; }
-keep class xyz.x91m0n.oxsong.playback.sync.** { *; }

# Playback, DSP & Home Screen Widget
-keep class xyz.x91m0n.oxsong.playback.** { *; }
-keep class xyz.x91m0n.oxsong.widget.** { *; }
-keep class xyz.x91m0n.oxsong.data.scanner.MediaStoreThumbnailFetcher** { *; }

# OkHttp / Okio
-dontwarn okio.**
-dontwarn org.codehaus.mojo.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Media3
-dontwarn androidx.media3.**
