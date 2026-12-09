// Copyright (c) 2026 ButcheCassidy - The Nomadic Rebel. Licensed under PolyForm Noncommercial 1.0.0. See LICENSE.

// Generates Pocket Box's Baseline and startup profiles on a connected phone (see BUILDING.md):
//   ./gradlew :app:generateBaselineProfile
// It is a test-only module: nothing in it ships inside the APK.
plugins {
    alias(libs.plugins.android.test)
    alias(libs.plugins.baselineprofile)
}

android {
    namespace = "io.github.butchecassidy.pocketbox.baselineprofile"
    compileSdk = 37

    defaultConfig {
        minSdk = 34
        targetSdk = 36
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    targetProjectPath = ":app"

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

baselineProfile {
    // Profiles are recorded on a real Pixel plugged in over USB, not on an emulator.
    useConnectedDevices = true
}

dependencies {
    implementation(libs.androidx.test.ext.junit)
    implementation(libs.androidx.test.runner)
    implementation(libs.androidx.test.uiautomator)
    implementation(libs.androidx.benchmark.macro.junit4)

    // Security pins (1.2.1): known advisories in versions pulled in by Media3 and androidx.benchmark.
    constraints {
        implementation(libs.pin.guava.android)
        implementation(libs.pin.wire.runtime)
    }
}
