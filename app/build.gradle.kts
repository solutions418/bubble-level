import java.util.Properties

plugins {
    id("com.android.application")
}

// Release signing is read from a properties file kept OUTSIDE the repository.
// Default location: ~/.android-keys/bubble-level.properties
// (override with -PlevelKeystoreProps=/path/to/file). Without it, the
// release APK is built unsigned.
val keystorePropsFile = file(
    providers.gradleProperty("levelKeystoreProps").getOrElse(
        System.getProperty("user.home") + "/.android-keys/bubble-level.properties"
    )
)
val keystoreProps = Properties().apply {
    if (keystorePropsFile.exists()) keystorePropsFile.inputStream().use { load(it) }
}

android {
    namespace = "io.github.solutions418.level"
    compileSdk = 36

    defaultConfig {
        applicationId = "io.github.solutions418.level"
        minSdk = 26
        targetSdk = 36
        versionCode = 2
        versionName = "1.1.0"
    }

    signingConfigs {
        if (keystorePropsFile.exists()) {
            create("release") {
                storeFile = file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            if (keystorePropsFile.exists()) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    buildFeatures {
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    // Don't embed Google's encrypted dependency metadata block in the APK.
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }
}
