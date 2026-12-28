# Compose, Firebase and Maps ship their own rules.
# Firestore reads and writes these classes by field name.
-keep class com.example.cityslagalica.data.** { *; }

# Readable crash reports
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# No logging in release: messages can contain user IDs and locations
-assumenosideeffects class android.util.Log {
    public static *** d(...);
    public static *** v(...);
    public static *** i(...);
    public static *** w(...);
    public static *** e(...);
    public static *** wtf(...);
}
