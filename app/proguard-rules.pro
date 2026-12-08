# R8 / ProGuard rules for CanZE (full mode, with optimisation and obfuscation). Library rules
# (kotlinx.serialization, androidx, Car App Library, Firebase, usb-serial) come with the libraries;
# the manifest components and the classes named in layouts are kept by AGP.

# Readable stack traces: Crashlytics and the GitHub release get the mapping file
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# WidgetFactory builds the widgets of the classic dashboard by class name (Class.forName)
-keep class lu.fisch.canze.widgets.** extends lu.fisch.canze.widgets.Drawable {
    public <init>();
}

# Screens.id is the simple class name of a screen; it is stored in shortcuts and intents, so it must
# stay the same from one build to the next
-keepnames class lu.fisch.canze.ui.navigation.Screen
-keepnames class * implements lu.fisch.canze.ui.navigation.Screen

# AndroidDongleFinder shows the class name of the USB serial driver
-keepnames class * implements com.hoho.android.usbserial.driver.UsbSerialDriver
