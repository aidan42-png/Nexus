plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    // Local, offline language-model runtime (no API key required).
    // 0.16.1 is compatible with the Kotlin 2.2 compiler used by this project.
    // Coroutines power background model loading and streamed responses.
    
}

android {
    namespace = "com.nexus.mobileagent"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.nexus.mobileagent"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation("com.google.ai.edge.litertlm:litertlm-android:0.16.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
}
