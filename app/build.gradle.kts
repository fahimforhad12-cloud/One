plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "app.sawari.launcher"
    compileSdk = 35

    defaultConfig {
        applicationId = "app.sawari.launcher"
        minSdk = 23 // Android 6: the oldest version common on head units
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
    }
    signingConfigs {
        // A shared, non-secret key so every build installs over the last one.
        // Replace it with a private key before selling or publishing the app.
        create("shared") {
            storeFile = file("shared-test.keystore")
            storePassword = "android"
            keyAlias = "sawari"
            keyPassword = "android"
        }
    }
    buildTypes {
        debug { signingConfig = signingConfigs.getByName("shared") }
        release { signingConfig = signingConfigs.getByName("shared") }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies { testImplementation("junit:junit:4.13.2") }
