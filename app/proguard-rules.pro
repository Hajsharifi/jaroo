# Jaroo R8 rules

-keepattributes *Annotation*, InnerClasses, EnclosingMethod, Signature

# LiteRT-LM is loaded through JNI and reflection.
-keep class com.google.ai.edge.litertlm.** { *; }
-dontwarn com.google.ai.edge.litertlm.**
-keep class com.google.mediapipe.** { *; }
-dontwarn com.google.mediapipe.**

# Room entities and DAOs are referenced from generated code and SQL.
-keep class ir.jaroo.data.db.entity.** { *; }
-keep class ir.jaroo.data.db.dao.** { *; }

# Kotlin serialization uses generated serializers and annotations.
-keep class kotlinx.serialization.** { *; }
-keepclassmembers class * {
    @kotlinx.serialization.Serializable <fields>;
}

# Coil 2 discovers fetchers and decoders through ServiceLoader/reflection.
-keep class coil.** { *; }
-dontwarn coil.**

# The application class is named in the manifest.
-keep class ir.jaroo.JarooApp { *; }
