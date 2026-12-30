-keepattributes *Annotation*
-keepclassmembers class * {
    @kotlinx.serialization.Serializable *;
}
-keepnames class com.kobrix.code.core.model.** { *; }
-dontwarn okhttp3.**
-dontwarn okio.**
