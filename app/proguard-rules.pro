# Preserve Conscrypt classes used by local ADB TLS 1.3 pairing
-keep class org.conscrypt.** { *; }
-dontwarn org.conscrypt.**
-dontwarn dalvik.system.**
-dontwarn sun.security.**
