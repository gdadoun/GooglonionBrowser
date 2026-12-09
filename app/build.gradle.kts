plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.googlonion.browser"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.googlonion.browser"
        minSdk = 26
        targetSdk = 35
        versionCode = 2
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

dependencies {
    implementation("info.guardianproject:tor-android:0.4.8.16.2")
    implementation("androidx.webkit:webkit:1.14.0")
}
