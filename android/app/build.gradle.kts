plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "br.com.muralhadoreino"
    compileSdk = 36

    defaultConfig {
        applicationId = "br.com.muralhadoreino"
        minSdk = 26
        targetSdk = 36
        versionCode = 7
        versionName = "2.5"
    }

    buildTypes {
        debug {
            // versão de teste: outro app, com tudo liberado (só para revisar no emulador)
            applicationIdSuffix = ".teste"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            // assinado com a chave de debug local para instalar direto no celular (uso pessoal)
            signingConfig = signingConfigs.getByName("debug")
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

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.9.3")

    testImplementation("junit:junit:4.13.2")
}

tasks.withType<Test> {
    testLogging { showStandardStreams = true }
}
