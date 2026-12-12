# R8 rules for Octavia release builds.

# Keep line numbers so crash reports (CrashLog) still point to the right place.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# kotlinx.serialization: keep the GitHub API models and their generated serializers.
-keepattributes *Annotation*, InnerClasses, Signature
-dontnote kotlinx.serialization.**
-keep,includedescriptorclasses class com.adishura.octavia.data.**$$serializer { *; }
-keepclassmembers class com.adishura.octavia.data.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclasseswithmembers class com.adishura.octavia.data.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# OkHttp optional platform classes that aren't on Android.
-dontwarn org.bouncycastle.**
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**
