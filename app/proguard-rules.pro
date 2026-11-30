# Droidisland release rules.
#
# Shrinking is enabled to remove the thousands of unused Material icon classes;
# obfuscation stays off so reflection through Shizuku and crash reports remain readable.
-dontobfuscate

-keepattributes Signature,*Annotation*,InnerClasses,EnclosingMethod

# Shizuku talks to a separate process through reflection and AIDL stubs.
-keep class rikka.shizuku.** { *; }
-keep class moe.shizuku.** { *; }
-dontwarn rikka.shizuku.**

# kotlinx.serialization generates serializers looked up at runtime.
-keep class kotlinx.serialization.** { *; }
-keepclassmembers class **$$serializer { *; }
-keep,includedescriptorclasses class com.droidisland.app.**$$serializer { *; }
-keepclasseswithmembers class * {
    kotlinx.serialization.KSerializer serializer(...);
}

# Navigation 3 resolves routes through generated serializers as well.
-keep class androidx.navigation3.** { *; }
-keepclassmembers class androidx.navigation3.** { *; }
-dontwarn androidx.navigation3.**
