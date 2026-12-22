# Android components instantiated by the system or reflection
-keep class com.omux.launcher.MainActivity { *; }
-keep class com.omux.launcher.service.ScreenLockAdminReceiver { *; }
-keep public class com.omux.launcher.LauncherViewModel {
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
-keep,includedescriptorclasses class com.omux.launcher.model.**$$serializer { *; }
-keep class com.omux.launcher.model.** { *; }
-keepclassmembers class com.omux.launcher.model.** {
    *** Companion;
}
-keepclasseswithmembers class com.omux.launcher.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Preserve enum values() / valueOf() for serialized enums and theme IDs
-keepclassmembers enum com.omux.launcher.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Keep Jetpack Compose runtime annotations & metadata
-keep class androidx.compose.runtime.** { *; }
