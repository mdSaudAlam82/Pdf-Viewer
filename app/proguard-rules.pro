# Add project specific ProGuard rules here.
# For more details, see http://developer.android.com/guide/developing/tools/proguard.html

# --- 1. Remove Logs in Production (Performance & Security) ---
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int i(...);
    public static int w(...);
    public static int d(...);
    public static int e(...);
}

# --- 2. Jetpack Compose Rules ---
-keep class androidx.compose.** { *; }
-keepclassmembers class ** {
    @androidx.compose.runtime.Composable *;
}

# --- 3. Kotlin Coroutines (Safety Net) ---
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-keep class kotlinx.coroutines.** { *; }

# --- 4. Architecture Components (ViewModel & Navigation) ---
-keep class androidx.lifecycle.** { *; }
-keep class androidx.navigation.** { *; }

# --- 5. App Specific ViewModels and Data Classes ---
# Ye rule assure karega ki tere state objects shrink na ho jayein
-keep class com.example.pdfviewer.viewmodel.** { *; }

# --- 6. Debugging (Optional but Recommended) ---
# Uncomment this to preserve the line number information for debugging stack traces.
#-keepattributes SourceFile,LineNumberTable