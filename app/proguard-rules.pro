# Android components instantiated by the system or reflection
-keep class com.omarchylauncher.MainActivity { *; }
-keep class com.omarchylauncher.service.LockScreenAccessibilityService { *; }
-keep public class com.omarchylauncher.LauncherViewModel {
    public <init>(android.app.Application);
}

# Preserve LauncherApps.Callback implementations
-keep class * extends android.content.pm.LauncherApps$Callback { *; }

# Preserve Kotlinx Serialization models & serializers
-keepattributes *Annotation*, InnerClasses, Signature
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.omarchylauncher.model.**$$serializer { *; }
-keep class com.omarchylauncher.model.** { *; }
-keepclassmembers class com.omarchylauncher.model.** {
    *** Companion;
}
-keepclasseswithmembers class com.omarchylauncher.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Preserve enum values() / valueOf() for serialized enums and theme IDs
-keepclassmembers enum com.omarchylauncher.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Keep Jetpack Compose runtime annotations & metadata
-keep class androidx.compose.runtime.** { *; }
