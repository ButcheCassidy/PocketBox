// Copyright (c) 2026 ButcheCassidy - The Nomadic Rebel. Licensed under PolyForm Noncommercial 1.0.0. See LICENSE.

// Security pins (1.2.1): fixed versions of libraries the build tools pull in indirectly (AGP, lint,
// bundletool, jetifier, KSP/Room compiler). None of them ships in the APK. Remove a pin once the
// tool that pulls it in requires that version or newer by itself. See SECURITY.md and BUILDING.md.
buildscript {
    // Lock the build tools too (AGP, Kotlin, KSP and what they pull in): see dependency locking below.
    configurations.classpath { resolutionStrategy.activateDependencyLocking() }
    dependencies {
        constraints {
            classpath("org.bouncycastle:bcprov-jdk18on:1.87")
            classpath("org.bouncycastle:bcpkix-jdk18on:1.87")
            classpath("org.bouncycastle:bcutil-jdk18on:1.87")
            classpath("org.bitbucket.b_c:jose4j:0.9.7")
            classpath("org.jdom:jdom2:2.0.6.1")
            classpath("com.google.guava:guava:33.7.2-jre")
            classpath("org.apache.commons:commons-lang3:3.18.0")
            classpath("org.apache.httpcomponents:httpclient:4.5.14")
        }
    }
}

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.test) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.room) apply false
    alias(libs.plugins.baselineprofile) apply false
}

val securityPins = listOf(
    "org.bouncycastle:bcprov-jdk18on:1.87", "org.bouncycastle:bcpkix-jdk18on:1.87",
    "org.bouncycastle:bcutil-jdk18on:1.87", "org.bitbucket.b_c:jose4j:0.9.7",
    "org.jdom:jdom2:2.0.6.1", "com.google.guava:guava:33.7.2-jre",
    "org.apache.commons:commons-lang3:3.18.0", "org.apache.httpcomponents:httpclient:4.5.14",
)

subprojects {
    // Dependency locking: a resolved version can only change when the lock files are regenerated
    // on purpose (./gradlew dependencies --write-locks, see BUILDING.md).
    dependencyLocking { lockAllConfigurations() }
    configurations.configureEach {
        if (name == "androidLintTool" || name.endsWith("kspClasspath") ||
            name.endsWith("KotlinProcessorClasspath")
        ) {
            resolutionStrategy.force(*securityPins.toTypedArray())
        }
    }
}
