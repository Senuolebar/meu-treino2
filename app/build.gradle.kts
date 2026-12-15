plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.yan.meutreino"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.yan.meutreino"
        minSdk = 26
        targetSdk = 34
        // Número da versão = número da compilação no GitHub (aumenta sozinho).
        val numero = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()
        versionCode = numero
        versionName = "1.$numero"
    }

    // Chave fixa: todas as versões têm a mesma assinatura e instalam por cima.
    signingConfigs {
        create("fixa") {
            storeFile = file("meutreino.keystore")
            storePassword = "meutreino123"
            keyAlias = "meutreino"
            keyPassword = "meutreino123"
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("fixa")
        }
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("fixa")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.14"
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.06.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.activity:activity-compose:1.9.0")
    implementation("androidx.core:core-ktx:1.13.1")
}
