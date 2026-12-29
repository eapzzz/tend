# kotlinx.serialization keeps generated serializers via its bundled rules.
-keepattributes *Annotation*, InnerClasses

# Glance makes a widget's actions by class name; without this R8 drops their constructors and a tap does nothing.
-keepclassmembers class * implements androidx.glance.appwidget.action.ActionCallback { <init>(); }
