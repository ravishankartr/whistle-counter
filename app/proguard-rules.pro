# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# Keep JTransforms classes
-keep class org.jtransforms.** { *; }
-dontwarn org.jtransforms.**

# Keep Timber
-dontwarn org.jetbrains.annotations.**
