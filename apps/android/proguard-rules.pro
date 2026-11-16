# kotlinx.serialization: keep generated serializers for the event log and backup payloads.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keep,includedescriptorclasses class app.anoiko.core.**$$serializer { *; }
-keepclassmembers class app.anoiko.core.** {
    *** Companion;
}
-keepclasseswithmembers class app.anoiko.core.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Bouncy Castle: only the Argon2 generator is used; let R8 drop the rest.
-dontwarn org.bouncycastle.**
