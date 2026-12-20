-keepclassmembers class * extends android.webkit.WebViewClient { *; }
-keepclassmembers class * extends android.webkit.WebChromeClient { *; }
# The personal TV variant uses WebRTC through JNI for live Cast.
-keep class org.webrtc.** { *; }
