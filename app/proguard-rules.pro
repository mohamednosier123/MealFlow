# Keep the app's own classes and everything the DI graph, Room and the serializers generate for them.
-keep class com.app.mealflow.** { *; }
-keepclassmembers class com.app.mealflow.** { *; }
# Retrofit and kotlinx.serialization need their runtime annotations.
-keepattributes *Annotation*, InnerClasses, Signature, Exceptions
-dontwarn org.osmdroid.**
