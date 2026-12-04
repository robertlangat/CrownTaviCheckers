plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.crowntave.checkers"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.crowntave.checkers"
        minSdk = 24
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // AdMob. The App ID is the real one in every build; ad units are real only in release.
        manifestPlaceholders["admobAppId"] = "ca-app-pub-8306955081407788~9630338073"
        buildConfigField("String", "ADMOB_BANNER_ID", "\"ca-app-pub-8306955081407788/6984652576\"")
        buildConfigField("String", "ADMOB_INTERSTITIAL_ID", "\"ca-app-pub-8306955081407788/8344342415\"")
        // Only English strings ship, which trims the download.
        resourceConfigurations += listOf("en")
    }

    // Release signing is read from environment variables or ~/.gradle/gradle.properties so no key
    // or password is ever committed. See README "Signing for Google Play".
    val keystorePath = (project.findProperty("CROWNTAVE_KEYSTORE") as String?) ?: System.getenv("CROWNTAVE_KEYSTORE")
    signingConfigs {
        if (keystorePath != null) {
            create("release") {
                storeFile = file(keystorePath)
                storePassword = (project.findProperty("CROWNTAVE_KEYSTORE_PASSWORD") as String?) ?: System.getenv("CROWNTAVE_KEYSTORE_PASSWORD")
                keyAlias = (project.findProperty("CROWNTAVE_KEY_ALIAS") as String?) ?: System.getenv("CROWNTAVE_KEY_ALIAS")
                keyPassword = (project.findProperty("CROWNTAVE_KEY_PASSWORD") as String?) ?: System.getenv("CROWNTAVE_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        debug {
            // Google's official test units: safe to view and tap while testing on your phone.
            buildConfigField("String", "ADMOB_BANNER_ID", "\"ca-app-pub-3940256099942544/9214589741\"")
            buildConfigField("String", "ADMOB_INTERSTITIAL_ID", "\"ca-app-pub-3940256099942544/1033173712\"")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (keystorePath != null) signingConfig = signingConfigs.getByName("release")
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
    packaging {
        resources.excludes += setOf("/META-INF/{AL2.0,LGPL2.1}", "DebugProbesKt.bin", "kotlin-tooling-metadata.json")
    }
}

dependencies {
    implementation(project(":core"))

    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")

    // Ads and consent (GDPR/UK) via Google's User Messaging Platform
    implementation("com.google.android.gms:play-services-ads:23.6.0")
    implementation("com.google.android.ump:user-messaging-platform:3.1.0")

    // Instrumented UI smoke tests (not packaged in release builds)
    androidTestImplementation(composeBom)
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:runner:1.6.2")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
