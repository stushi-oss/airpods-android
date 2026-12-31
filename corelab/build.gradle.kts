import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
}

android {
    namespace = "app.airpodsandroid.corelab"
    compileSdk = 37
    compileSdkMinor = 1

    defaultConfig {
        applicationId = "app.airpodsandroid.corelab"
        // BluetoothSocketSettings and createUsingSocketSettings are public API 37 contracts.
        minSdk = 37
        targetSdk = 37
        versionCode = 3
        versionName = "0.1.2"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    testOptions {
        unitTests.isIncludeAndroidResources = false
    }
}

base {
    archivesName.set("lilt-corelab")
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation("androidx.core:core:1.20.0")

    testImplementation("junit:junit:4.13.2")
}
