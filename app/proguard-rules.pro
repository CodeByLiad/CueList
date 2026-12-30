# R8 runs only on release builds, so anything it breaks breaks nowhere else until
# someone installs the release APK. Everything below exists because of that.

-keepattributes *Annotation*, InnerClasses, Signature, EnclosingMethod
-dontnote kotlinx.serialization.**

# ---------------------------------------------------------------- serialization
# The whole library is one JSON blob in DataStore. If R8 renames a property, a
# generated serializer or an enum constant, the app still compiles, still runs,
# and silently fails to read a list that was saved by an earlier build. These
# rules are the difference between that and a working release.

# Keep every generated serializer reachable from its @Serializable class.
-keepclassmembers @kotlinx.serialization.Serializable class ** {
    *** Companion;
    *** INSTANCE;
    kotlinx.serialization.KSerializer serializer(...);
}
-if @kotlinx.serialization.Serializable class **
-keepclassmembers class <1> {
    static <1>$Companion Companion;
}
-if @kotlinx.serialization.Serializable class ** {
    static **$* *;
}
-keepclassmembers class <2>$<3> {
    kotlinx.serialization.KSerializer serializer(...);
}

# Property names are the JSON keys, so they cannot be renamed.
-keepclassmembernames class com.jinatra.cuelist.data.** {
    <fields>;
}

# Enum constants are written to JSON by name: Film, Watching, Ready and the rest.
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
    **[] $VALUES;
    public *;
}

# ----------------------------------------------------------------- the widget
# Android instantiates these by name from the manifest and from RemoteViews, so
# nothing in the code refers to them and R8 cannot see that they are used.
-keep class com.jinatra.cuelist.data.RoadWidget { *; }
-keep class * extends android.appwidget.AppWidgetProvider { *; }
-keep class * extends android.content.BroadcastReceiver { *; }
