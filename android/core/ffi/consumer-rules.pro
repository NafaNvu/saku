# JNA looks classes and methods up by name.
-keep class com.sun.jna.** { *; }
-keep class * implements com.sun.jna.** { *; }
-keep class nafa.nekolabs.saku.ffi.** { *; }
-dontwarn java.awt.**
