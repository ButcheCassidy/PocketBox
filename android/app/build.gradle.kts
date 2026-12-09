// Copyright (c) 2026 ButcheCassidy - The Nomadic Rebel. Licensed under PolyForm Noncommercial 1.0.0. See LICENSE.

import com.android.build.api.artifact.SingleArtifact
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
    alias(libs.plugins.baselineprofile)
}

// Signing secrets come from keystore.properties (git-ignored) or environment variables (CI).
// Nothing secret is ever written in this file.
val keystoreProperties = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.isFile) file.inputStream().use(::load)
}

fun signingValue(propertyKey: String, environmentKey: String): String? =
    keystoreProperties.getProperty(propertyKey)?.takeIf { it.isNotBlank() }
        ?: providers.environmentVariable(environmentKey).orNull?.takeIf { it.isNotBlank() }

val releaseStoreFile = signingValue("storeFile", "POCKETBOX_KEYSTORE_FILE")
val releaseStorePassword = signingValue("storePassword", "POCKETBOX_KEYSTORE_PASSWORD")
val releaseKeyAlias = signingValue("keyAlias", "POCKETBOX_KEY_ALIAS")
val releaseKeyPassword = signingValue("keyPassword", "POCKETBOX_KEY_PASSWORD")
val hasReleaseSigning = listOf(releaseStoreFile, releaseStorePassword, releaseKeyAlias, releaseKeyPassword)
    .all { it != null }

android {
    namespace = "io.github.butchecassidy.pocketbox"
    // Compile against API 37 because Compose 1.12 and Material 3 Expressive require it. This only
    // changes which APIs the compiler knows about; runtime behaviour is set by targetSdk (36, Android 16).
    compileSdk = 37

    defaultConfig {
        applicationId = "io.github.butchecassidy.pocketbox"
        minSdk = 34
        targetSdk = 36
        versionCode = 6
        versionName = "1.3.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // Every supported Pixel (8 and later) is 64-bit only.
        ndk { abiFilters += "arm64-v8a" }
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = rootProject.file(releaseStoreFile!!)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
                // v1 (JAR) signing is pointless on Android 14+; v2 and v3 are what Android checks.
                enableV1Signing = false
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            } else {
                logger.warn("Pocket Box: no keystore found, so the release APK will be UNSIGNED. See BUILDING.md, step 2.")
            }
        }
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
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

    // Pocket Box ships in English only, so drop other languages bundled by libraries.
    androidResources { localeFilters += "en" }

    // Keep the APK free of an encrypted dependency blob only Google can read (privacy, reproducibility).
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    packaging {
        resources.excludes += listOf("/META-INF/{AL2.0,LGPL2.1}", "DebugProbesKt.bin", "/META-INF/*.version")
    }

    // JVM tests of Media3 extractors call android.util.Log, Base64 and friends; the stubs return defaults
    // (null, 0, false) instead of throwing. Only affects unit tests, never the app.
    testOptions {
        unitTests.isReturnDefaultValues = true
    }

    lint {
        abortOnError = true
        checkReleaseBuilds = true
        // Versions are checked by hand against advisories (see BUILDING.md, "Versions"), not by lint.
        disable += listOf("GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion")
    }
}

kotlin {
    compilerOptions {
        optIn.addAll(
            "androidx.compose.material3.ExperimentalMaterial3Api",
            "androidx.compose.material3.ExperimentalMaterial3ExpressiveApi",
            "androidx.media3.common.util.UnstableApi",
        )
    }
}

composeCompiler {
    stabilityConfigurationFiles.add(layout.projectDirectory.file("compose-stability.conf"))
}

room {
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.animation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.graphics.shapes)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.session)
    implementation(libs.androidx.media3.common)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.documentfile)
    implementation(libs.androidx.palette.ktx)
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.glance.material3)
    implementation(libs.androidx.profileinstaller)
    baselineProfile(project(":baselineprofile"))

    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.collections.immutable)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)

    // Security pin (1.2.1): Media3 brings Guava 33.3.1-android, which has a known High advisory.
    constraints {
        implementation(libs.pin.guava.android)
    }
}

/**
 * Fails the build if the final (merged) manifest ever asks for network access, whichever library
 * tries to add it. Runs before every assemble, bundle, package and install of every variant, and with check.
 */
abstract class NoNetworkPermissionCheck : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val manifest: RegularFileProperty

    @get:OutputFile
    abstract val report: RegularFileProperty

    @TaskAction
    fun check() {
        val forbidden = Regex("""<uses-permission[^>]*android:name=["']android\.permission\.(INTERNET|ACCESS_NETWORK_STATE)["']""")
        val found = forbidden.findAll(manifest.get().asFile.readText()).map { it.groupValues[1] }.toList()
        if (found.isNotEmpty()) {
            throw GradleException("Pocket Box must never go online, but the merged manifest requests: ${found.joinToString()}")
        }
        report.get().asFile.writeText("No network permission in the merged manifest.\n")
    }
}

androidComponents {
    onVariants { variant ->
        val name = variant.name.replaceFirstChar { it.uppercase() }
        val check = tasks.register<NoNetworkPermissionCheck>("check${name}NoNetworkPermission") {
            manifest.set(variant.artifacts.get(SingleArtifact.MERGED_MANIFEST))
            report.set(layout.buildDirectory.file("reports/no-network-permission/${variant.name}.txt"))
        }
        val guarded = setOf("assemble$name", "bundle$name", "package$name", "install$name", "check")
        tasks.matching { it.name in guarded }.configureEach { dependsOn(check) }
    }
}
