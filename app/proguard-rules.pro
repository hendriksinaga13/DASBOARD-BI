# M245 release shrinking rules.
# App code relies on enum valueOf()/name round-trips (settings JSON, Room converters) and
# org.json field names, so keep app classes intact and let R8 shrink only third-party code.
-keep class com.example.** { *; }
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
-dontwarn org.jetbrains.annotations.**
