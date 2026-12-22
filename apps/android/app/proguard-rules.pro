# Keep all Rust JNI native entrypoints intact under R8 minification.
-keep class id.uqi.kyoku.data.YtmCoreNative { *; }
-keepclasseswithmembernames class * {
    native <methods>;
}

# Keep Media3 session/player classes used reflectively.
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**
