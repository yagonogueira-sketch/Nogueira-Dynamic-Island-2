# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers @kotlinx.serialization.Serializable class com.seupacote.dynamicisland.** {
    *** Companion;
    *** INSTANCE;
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.seupacote.dynamicisland.**$$serializer { *; }

# Serviços referenciados só pelo Manifest
-keep class com.seupacote.dynamicisland.service.** { *; }

# OkHttp
-dontwarn okhttp3.internal.platform.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Mantém os nomes (facilita ler erros) e as classes do app usadas por reflexão/serialização
-dontobfuscate
-keep class com.seupacote.dynamicisland.data.** { *; }
-keep class com.seupacote.dynamicisland.ai.** { *; }
-keep class com.seupacote.dynamicisland.*Activity { *; }
