plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

// Адрес сервера для клиента.
//
//   • постоянный публичный (Tailscale Funnel): https://desktop-qfqhh7h.tailfeaac4.ts.net/
//     не зависит от Wi-Fi и IP компьютера, работает из мобильного интернета
//   • эмулятор:        http://10.0.2.2:8080/  (хост-машина с точки зрения эмулятора)
//   • реальный телефон в одной сети: http://<ip-компьютера>:8080/
//
// Значение можно переопределить при сборке, не меняя код:
//   .\gradlew.bat :android:app:assembleDebug -PenergyApiUrl=http://192.168.100.232:8080/
val apiBaseUrl: String = (project.findProperty("energyApiUrl") as String?)
    ?: "https://desktop-qfqhh7h.tailfeaac4.ts.net/"

android {
    namespace = "com.energyeffect"
    compileSdk = 37
    compileSdkMinor = 0

    defaultConfig {
        applicationId = "com.energyeffect"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables.useSupportLibrary = true
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
            // 10.0.2.2 — это хост-машина с точки зрения Android-эмулятора
            buildConfigField("String", "API_BASE_URL", "\"$apiBaseUrl\"")
        }
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            buildConfigField("String", "API_BASE_URL", "\"$apiBaseUrl\"")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            excludes += "/META-INF/INDEX.LIST"
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

// Room требует указать каталог со схемами — пригодится при миграциях.
ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(project(":shared"))

    // --- AndroidX Core и жизненный цикл ---
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)

    // --- Compose ---
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.extended)
    debugImplementation(libs.compose.ui.tooling)

    // --- Навигация ---
    implementation(libs.androidx.navigation.compose)

    // --- Внедрение зависимостей ---
    implementation(libs.hilt.android)
    implementation(libs.androidx.hilt.navigation.compose)
    ksp(libs.hilt.compiler)

    // --- Локальный кэш (Room) ---
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    // --- Фоновая синхронизация (offline-first) ---
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.hilt.work)
    ksp(libs.androidx.hilt.compiler)

    // --- Хранилище настроек ---
    implementation(libs.androidx.datastore.preferences)

    // --- Сеть ---
    implementation(libs.ktor.client.core)
    implementation(libs.ktor.client.okhttp)
    implementation(libs.ktor.client.content.negotiation)
    implementation(libs.ktor.client.logging)
    implementation(libs.ktor.serialization.json)

    testImplementation(libs.junit)
    testImplementation(libs.ktor.client.mock)
}
