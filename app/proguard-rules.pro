# Preserve SourceFile and LineNumberTable for readable crash stack traces
-keepattributes SourceFile,LineNumberTable
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod,Exceptions

# Android system & Manifest entry points
-keep public class * extends android.app.Application { *; }
-keep public class * extends android.app.Activity { *; }
-keep public class * extends android.app.Service { *; }
-keep public class * extends android.accessibilityservice.AccessibilityService { *; }
-keep public class * extends android.service.notification.NotificationListenerService { *; }
-keep public class * extends android.service.quicksettings.TileService { *; }
-keep public class * extends android.content.BroadcastReceiver { *; }
-keep public class * extends android.content.ContentProvider { *; }

# ViewModels resolved via ViewModelProvider.Factory
-keep class * extends androidx.lifecycle.ViewModel {
    <init>(...);
}

# Preserve enums for DataStore keys, JSON backup/restore, and navigation routes
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keep enum com.hapticks.app.** { *; }

# Kotlin Coroutines
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler
-keepclassmembers class kotlinx.coroutines.** {
    volatile <fields>;
}

# Keep native method names in libraries
-keepclasseswithmembernames class * {
    native <methods>;
}

# Strip debug-only logs while keeping warnings and errors
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
}

-dontwarn androidx.**
