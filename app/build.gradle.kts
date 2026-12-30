import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

val releaseSigningInputs = listOf(
    providers.environmentVariable("LILT_RELEASE_STORE_FILE"),
    providers.environmentVariable("LILT_RELEASE_STORE_PASSWORD"),
    providers.environmentVariable("LILT_RELEASE_KEY_ALIAS"),
    providers.environmentVariable("LILT_RELEASE_KEY_PASSWORD"),
)
require(releaseSigningInputs.none { it.isPresent } || releaseSigningInputs.all { it.isPresent }) {
    "Set all four LILT_RELEASE_* signing variables, or none for an unsigned release build."
}

android {
    namespace = "app.airpodsandroid.manager"
    compileSdk = 37
    compileSdkMinor = 1

    defaultConfig {
        applicationId = "app.airpodsandroid.manager"
        minSdk = 26
        targetSdk = 37
        versionCode = 2
        versionName = "0.2.0-prototype"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables.useSupportLibrary = true
    }

    signingConfigs {
        if (releaseSigningInputs.all { it.isPresent }) {
            create("release") {
                storeFile = file(releaseSigningInputs[0].get())
                storePassword = releaseSigningInputs[1].get()
                keyAlias = releaseSigningInputs[2].get()
                keyPassword = releaseSigningInputs[3].get()
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("release")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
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

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }

    testOptions {
        unitTests.isIncludeAndroidResources = false
    }
}

// Gradle's standard output naming feeds AGP's variant APK file names, so both
// debug and release artifacts are emitted directly without a post-build rename.
base {
    archivesName.set("lilt-prototype")
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2026.12.00")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation("androidx.activity:activity-compose:1.13.1")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.1")
    implementation("androidx.window:window:1.5.0")

    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")

    testImplementation("junit:junit:4.13.2")

    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.7.0")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
}
