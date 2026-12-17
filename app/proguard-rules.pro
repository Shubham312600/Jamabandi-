# Add project specific ProGuard rules here.
# By default, the flags in this file are appended to flags specified
# in the Android SDK proguard-android-optimize.txt file.

# Preserve stack trace line numbers
-keepattributes SourceFile,LineNumberTable

# Jsoup HTML parser
-keeppackagenames org.jsoup.nodes
-keepclassmembers class org.jsoup.nodes.** { *; }

# OkHttp & Okio
-dontwarn okhttp3.**
-dontwarn okio.**
-keepnames class okhttp3.internal.publicsuffix.PublicSuffixDatabase
