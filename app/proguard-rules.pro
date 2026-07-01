# --- kotlinx.serialization ---
# The library ships most rules; keep generated serializers and @Serializable models.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class **$$serializer { *; }
-keep,includedescriptorclasses class com.doodle.**$$serializer { *; }
-keepclassmembers @kotlinx.serialization.Serializable class com.doodle.** {
    *** Companion;
    <fields>;
}

# --- OpenCV (JNI) ---
-keep class org.opencv.** { *; }
-keepclasseswithmembernames class * { native <methods>; }

# --- ML Kit (ships its own rules, but be safe) ---
-keep class com.google.mlkit.** { *; }

# --- Room (also has consumer rules) ---
-keep class com.doodle.core.database.** { *; }

# Hilt handles its own keep rules via the Gradle plugin.
