# JNI: libvelora_tinyasr.so looks this class and its methods up by name, so they must not be renamed or removed.
-keep class com.velora.musicplayer.core.lyricsai.TinyAsrNative { *; }
-keepclasseswithmembernames class * { native <methods>; }
