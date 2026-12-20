# WebRTC resolves these types and callbacks through JNI.
-keep class org.webrtc.** { *; }
# Wireless debugging pairing loads Conscrypt by name and calls its TLS exporter.
-keep class org.conscrypt.** { *; }
-keep class io.github.muntashirakon.crypto.** { *; }
