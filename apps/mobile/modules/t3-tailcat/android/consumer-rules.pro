# gomobile resolves Java classes, methods and fields by name from libgojni.
# The extracted classes.jar does not contribute AAR consumer rules automatically.
-keep class go.** { *; }
-keep class com.t3tools.tailcat.** { *; }
