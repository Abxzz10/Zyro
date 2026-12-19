plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.zyro.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.zyro.app"
        minSdk = 24
        targetSdk = 34
        versionCode = 1
        versionName = "0.1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            // API key / endpoint sensitif disuntikkan via BuildConfig saat build production
            // buildConfigField("String", "DOWNLOADER_API_KEY", "\"${System.getenv("DOWNLOADER_API_KEY")}\"")
        }
    }

    buildFeatures {
        viewBinding = true
        buildConfig = true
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
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.constraintlayout:constraintlayout:2.1.4")
    implementation("androidx.fragment:fragment-ktx:1.8.3")
    implementation("androidx.coordinatorlayout:coordinatorlayout:1.2.0")

    // Runtime Node.js tertanam untuk Baileys (sound sticker)
    // implementation("io.github.nodejs-mobile:nodejs-mobile-android:<version>")
}
