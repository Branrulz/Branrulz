plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    // Screenshot tests: renders screens on a computer, no phone or emulator needed.
    id("app.cash.paparazzi")
}

android {
    namespace = "com.branrulz.recipebox"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.branrulz.recipebox"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
        // Address of the sync service (sync-server/) once it's deployed. Set it in
        // gradle.properties as recipeBoxSyncUrl=https://..., or type it in the app.
        buildConfigField("String", "SYNC_URL", "\"${project.findProperty("recipeBoxSyncUrl") ?: ""}\"")
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            // Signed with the debug key so test builds can be installed and shared with friends.
            // Set up a real release key before publishing to the Play Store.
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
        buildConfig = true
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
    debugImplementation("androidx.compose.ui:ui-tooling")

    testImplementation("junit:junit:4.13.2")
    // Real org.json for JVM unit tests (Android's copy is only available on a device).
    testImplementation("org.json:json:20240303")
}
