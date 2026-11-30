# Media3, Coil, DataStore and Room ship their own consumer ProGuard rules, so
# nothing app-specific is required for them here.

# R8 still obfuscates (names are shortened, which is the point), but keep the
# attributes that make a Play Console or crash-report stack trace readable.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Verbose/debug logging is compiled out of release builds entirely.
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
}
