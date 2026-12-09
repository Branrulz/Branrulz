import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    // Screenshot tests: renders screens on a computer, no phone or emulator needed.
    id("app.cash.paparazzi")
}

android {
    namespace = "com.branrulz.recipebox"
    compileSdk = 36

    defaultConfig {
        // The ID on Google Play. It can never change once the app is published.
        applicationId = "com.northstarsoftware.recipebox"
        minSdk = 26
        targetSdk = 36
        // Raise versionCode for every Google Play upload.
        versionCode = 6
        versionName = "1.3"
        // Address of the sync service (sync-server/) once it's deployed. Set it in
        // gradle.properties as recipeBoxSyncUrl=https://..., or type it in the app.
        buildConfigField("String", "SYNC_URL", "\"${project.findProperty("recipeBoxSyncUrl") ?: ""}\"")
    }

    // Google Play upload key. Its passwords live in keystore.properties next to this
    // project (never in git); without that file, release builds use the debug key.
    val keyProps = rootProject.file("keystore.properties").takeIf { it.exists() }?.let { f ->
        Properties().apply { f.inputStream().use { load(it) } }
    }
    signingConfigs {
        if (keyProps != null) {
            create("upload") {
                storeFile = file(keyProps.getProperty("storeFile"))
                storePassword = keyProps.getProperty("storePassword")
                keyAlias = keyProps.getProperty("keyAlias")
                keyPassword = keyProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            // Test builds install next to the Play Store copy, as "Recipe Box test".
            applicationIdSuffix = ".test"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = if (keyProps != null) signingConfigs.getByName("upload") else signingConfigs.getByName("debug")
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
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui-tooling-preview")
    // Reads text in recipe photos and PDFs, on the phone (nothing uploaded). The Play Services
    // version keeps the app small; the phone downloads the reading model once, in the background.
    implementation("com.google.android.gms:play-services-mlkit-text-recognition:19.0.1")
    // Reads which way up a camera photo was taken.
    implementation("androidx.exifinterface:exifinterface:1.3.7")
    // Google's in-app rating box (asked once, after the third card).
    implementation("com.google.android.play:review-ktx:2.0.2")
    debugImplementation("androidx.compose.ui:ui-tooling")

    testImplementation("junit:junit:4.13.2")
    // Real org.json for JVM unit tests (Android's copy is only available on a device).
    testImplementation("org.json:json:20240303")
}
