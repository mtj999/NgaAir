# 仅抑制告警；OkHttp / Okio / Jsoup 依赖库自带 consumer ProGuard，勿整包 -keep
-dontwarn org.jspecify.annotations.NullMarked
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn coil.**
-dontwarn androidx.compose.**
-dontwarn kotlinx.coroutines.**
