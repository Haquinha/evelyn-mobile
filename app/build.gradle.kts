plugins {
    id("com.chaquo.python")
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}
android {
    namespace = "br.luigi.evelyn"
    compileSdk = 35
    defaultConfig {
        applicationId = "br.luigi.evelyn"
        minSdk = 30
        targetSdk = 34
        versionCode = 7
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
        versionName = "0.7"
    }
    signingConfigs {
        getByName("debug") {
            storeFile = rootProject.file("evelyn.p12")
            storeType = "pkcs12"
            storePassword = "evelyn123"
            keyAlias = "evelyn"
            keyPassword = "evelyn123"
        }
    }
    buildFeatures { compose = true }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
chaquopy {
    defaultConfig {
        version = "3.11"
        pip {
            install("aiohttp==3.10.10")
            install("edge-tts")
        }
    }
}
dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.animation:animation")
    implementation("com.alphacephei:vosk-android:0.3.47")
    implementation("net.java.dev.jna:jna:5.13.0@aar")
    implementation("androidx.activity:activity-compose:1.9.3")
}
