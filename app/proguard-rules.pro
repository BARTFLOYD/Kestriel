# Kestriel R8 / ProGuard — applied when release minify is on
# (release.isMinifyEnabled = KEYSTORE_PATH is set in CI)

# ---------------------------------------------------------------------------
# Debug-friendly traces (optional; cheap)
# ---------------------------------------------------------------------------
-keepattributes SourceFile,LineNumberTable,Exceptions,InnerClasses,Signature,*Annotation*
-renamesourcefileattribute SourceFile

# ---------------------------------------------------------------------------
# youtubedl-android (io.github.junkfood02 / com.yausername)
# JNI + reflection + zip extract of Python/FFmpeg packages.
# Upstream library proguard-rules.pro + issue #284 (release-only extract fail).
# ---------------------------------------------------------------------------
-keep class com.yausername.** { *; }
-keepclassmembers class com.yausername.** { *; }
-keepnames class com.yausername.**
-dontwarn com.yausername.**

# Apache Commons Compress — used to unzip bundled python/ffmpeg packages
-keep class org.apache.commons.compress.** { *; }
-keep class org.apache.commons.compress.archivers.zip.** { *; }
-dontwarn org.apache.commons.compress.**

# Commons IO used by youtubedl-android FileUtils paths
-keep class org.apache.commons.io.** { *; }
-dontwarn org.apache.commons.io.**

# Jackson — VideoInfo / getInfo JSON mapping (ObjectMapper)
-keep class com.fasterxml.jackson.** { *; }
-keep class com.yausername.youtubedl_android.mapper.** { *; }
-keepclassmembers class * {
    @com.fasterxml.jackson.annotation.* <fields>;
    @com.fasterxml.jackson.annotation.* <methods>;
}
-dontwarn com.fasterxml.jackson.**

# Chromium bits sometimes referenced by packaging tooling
-keep class org.chromium.** { *; }
-dontwarn org.chromium.**

# ---------------------------------------------------------------------------
# Native / JNI (youtubedl Python + FFmpeg .so, and any JNI entrypoints)
# R8 does not strip .so files; it can strip or rename Java/Kotlin classes that
# native code calls by name. Keep descriptors so JNI signatures stay valid.
# Bundled libs (via youtubedl-android): libpython*.so, libffmpeg.so, related.
# App packaging: extractNativeLibs=true + jniLibs.useLegacyPackaging=true.
# ---------------------------------------------------------------------------
-keepclasseswithmembernames,includedescriptorclasses class * {
    native <methods>;
}
-keepclassmembers,includedescriptorclasses class * {
    native <methods>;
}
# Classes that load or bridge native packages (reflection / System.loadLibrary)
-keepclassmembers class com.yausername.** {
    public <init>(...);
    public static <methods>;
    native <methods>;
}
-keep class com.yausername.ffmpeg.** { *; }
-keep class com.yausername.youtubedl_common.** { *; }
-keep class com.yausername.youtubedl_android.** { *; }
# .so binaries themselves are packaging artifacts (not R8-shrunk). Kept on device via
# extractNativeLibs + legacy jni packaging in build.gradle.kts / AndroidManifest.

# ---------------------------------------------------------------------------
# Media3 / ExoPlayer
# ---------------------------------------------------------------------------
-keep class androidx.media3.** { *; }
-keepclassmembers class * extends androidx.media3.common.Player { *; }
-dontwarn androidx.media3.**

# ---------------------------------------------------------------------------
# OkHttp / Okio (downloads + UrlSafety interceptor path)
# ---------------------------------------------------------------------------
-dontwarn okhttp3.**
-dontwarn okio.**
-keepnames class okhttp3.internal.publicsuffix.PublicSuffixDatabase

# ---------------------------------------------------------------------------
# Room (entities / DAOs referenced by name in generated code)
# ---------------------------------------------------------------------------
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-dontwarn androidx.room.paging.**

# ---------------------------------------------------------------------------
# Kotlin / Coroutines
# ---------------------------------------------------------------------------
-dontwarn kotlinx.coroutines.**
-keepclassmembers class kotlinx.coroutines.** { volatile <fields>; }

# ---------------------------------------------------------------------------
# Compose / Navigation (route types use kotlinx.serialization)
# ---------------------------------------------------------------------------
-keep class com.kestriel.ui.KestrielRoutes** { *; }
-keepnames class com.kestriel.ui.KestrielRoutes**

# ---------------------------------------------------------------------------
# Extract surface — keep interface + impl if ever looked up by name
# ---------------------------------------------------------------------------
-keep class com.kestriel.extract.** { *; }

# ---------------------------------------------------------------------------
# Vault / Security Crypto
# ---------------------------------------------------------------------------
-keep class androidx.security.crypto.** { *; }
-dontwarn androidx.security.crypto.**
