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
        versionCode = 29
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
        versionName = "2.9"
    }
    signingConfigs {
        getByName("debug") {
            storeFile = rootProject.file("evelyn.p12")
            storeType = "pkcs12"
            storePassword = System.getenv("CHAVE_SENHA")
            keyAlias = "evelyn"
            keyPassword = System.getenv("CHAVE_SENHA")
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
            install("cryptography==42.0.8")
            install("protobuf==4.25.3")
            install("aiofiles")
            install("androidtvremote2==0.2.1")
        }
    }
}
dependencies {
    implementation("androidx.camera:camera-camera2:1.3.4")
    implementation("androidx.camera:camera-lifecycle:1.3.4")
    implementation("androidx.camera:camera-view:1.3.4")
    implementation("androidx.core:core:1.13.1")
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.animation:animation")
    implementation("com.alphacephei:vosk-android:0.3.47")
    implementation("net.java.dev.jna:jna:5.13.0@aar")
    implementation("androidx.activity:activity-compose:1.9.3")
}
