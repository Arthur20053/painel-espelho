plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.espelho.painel"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.espelho.painel"
        minSdk = 26
        // targetSdk baixo de propósito: centrais automotivas costumam rodar
        // Android 9-12 e isso evita restrições novas de serviços em segundo plano.
        targetSdk = 29
        versionCode = 1
        versionName = "1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

// Sem dependências externas de propósito (só a stdlib do Kotlin, incluída pelo plugin).
