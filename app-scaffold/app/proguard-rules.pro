# Hermes Android — R8 rules (release: minify + shrinkResources).
#
# The app uses no reflection, no Gson/Moshi/kotlinx-serialization (JSON is
# parsed manually with org.json), and its libraries (Compose, Coil, Lottie,
# markdown renderer, Lucide drawables) ship their own consumer rules, so no
# broad -keep rules are needed. Manifest components (MainActivity,
# HermesForegroundService, BootReceiver, FileProvider) are kept by R8
# automatically from the manifest.

# Keep line numbers so in-app crash reports stay readable after obfuscation.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Kotlin coroutines: keep the volatile field R8 otherwise warns about.
-dontwarn kotlinx.coroutines.**
-keepclassmembernames class kotlinx.** {
    volatile <fields>;
}
