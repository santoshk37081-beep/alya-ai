# org.json is provided by the platform on device; keep for JVM-test parity.
-keep class org.json.** { *; }
-dontwarn org.json.**
# OkHttp / Okio
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
# Components named in manifests are kept by AGP automatically.
