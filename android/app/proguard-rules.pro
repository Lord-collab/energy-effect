# Правила ProGuard/R8 для релизной сборки.
# В проекте минификация пока выключена (isMinifyEnabled = false),
# но файл нужен, чтобы конфигурация сборки была полной.

# --- kotlinx.serialization ---
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class com.energyeffect.shared.dto.** {
    *** Companion;
}
-keepclasseswithmembers class com.energyeffect.shared.dto.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# --- Ktor ---
-dontwarn org.slf4j.**
-dontwarn io.ktor.**
