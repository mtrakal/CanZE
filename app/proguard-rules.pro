# R8 / ProGuard rules for CanZE. Library rules (kotlinx.serialization, androidx, Car App Library,
# Firebase) come with the libraries; the manifest components are kept by AGP.

# Readable stack traces
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

-dontoptimize
