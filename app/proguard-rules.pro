# Jaroo ProGuard Rules

# Keep Hilt generated classes
-keep class dagger.hilt.** { *; }
-keep class * extends dagger.hilt.android.HiltAndroidApp { *; }
-keep class * extends dagger.hilt.android.HiltApplication { *; }

# Keep Room entities and DAOs
-keep class ir.jaroo.data.db.entity.** { *; }
-keep class ir.jaroo.data.db.dao.** { *; }

# Keep Kotlin serialization
-keep class kotlinx.serialization.** { *; }
-keepclassmembers class * {
    @kotlinx.serialization.Serializable *;
}

# Keep OkHttp
-keep class okhttp3.** { *; }
-keep interface okhttp3.** { *; }
-dontwarn okhttp3.**

# Keep Coil
-keep class coil3.** { *; }

# Keep WorkManager
-keep class androidx.work.** { *; }

# Keep llama.cpp JNI
-keep class ir.jaroo.ai.LlamaCppEngine { *; }

# Keep Jaroo application class
-keep class ir.jaroo.JarooApp { *; }

# Keep Parcelable implementations
-keep class * implements android.os.Parcelable { *; }