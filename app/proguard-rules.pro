# Jsoup
-keep class org.jsoup.** { *; }
-dontwarn org.jspecify.annotations.NullMarked

# OkHttp / Okio
-dontwarn okhttp3.**
-dontwarn okio.**
-keep class okhttp3.** { *; }
-keep class okio.** { *; }

# Coil
-dontwarn coil.**

# Compose / coroutines
-dontwarn androidx.compose.**
-dontwarn kotlinx.coroutines.**
