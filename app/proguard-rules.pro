# R8 / ProGuard rules for CanZE. Library rules (Gson, kotlinx.serialization, androidx, Car App
# Library, Firebase) come with the libraries; the manifest components are kept by AGP.

# Gson (de)serializes these classes by reflection on their fields (ColorRanges, Timeplot).
# The generic type of the TypeToken subclasses needs the Signature attribute.
-keepattributes Signature
-keepclassmembers class lu.fisch.canze.classes.ColorRange { <fields>; }
-keepclassmembers class lu.fisch.canze.classes.TimePoint { <fields>; }

# Readable stack traces
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

-dontoptimize
