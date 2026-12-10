# Nothing reflective in this app; defaults are enough.

# ---- Network storage libraries ----
# smbj: its event bus finds handlers by annotation; optional Kerberos/JNDI/EL parts aren't on Android.
-keepclassmembers class * { @net.engio.mbassy.listener.Handler *; }
-keep class net.engio.mbassy.** { *; }
-dontwarn javax.el.**
-dontwarn org.ietf.jgss.**
-dontwarn javax.security.auth.**
-dontwarn sun.security.**
-dontwarn org.slf4j.**
# JSch loads its ciphers, key exchanges and MACs by class name.
-keep class com.jcraft.jsch.** { *; }
-dontwarn com.jcraft.jsch.**
-dontwarn org.apache.logging.log4j.**
-dontwarn org.newsclub.net.unix.**
-dontwarn com.sun.jna.**
-dontwarn org.ietf.jgss.**
-dontwarn java.lang.invoke.**
# BouncyCastle (used by smbj and JSch): only what they reference; optional JDK classes.
-dontwarn org.bouncycastle.**
-dontwarn javax.naming.**
# OkHttp ships its own rules; optional TLS providers:
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**
