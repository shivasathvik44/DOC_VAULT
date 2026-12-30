plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.ksp)
}

val visualHarness = providers.gradleProperty("vaultVisualHarness").orNull == "true"

android {
    namespace = "com.vault"
    compileSdk { version = release(37) { minorApiLevel = 1 } }
    buildToolsVersion = "37.0.0"
    defaultConfig {
        applicationId = if (visualHarness) "com.vault.visual" else "com.vault.prototype"
        minSdk = 26
        targetSdk = 37
        versionCode = 6
        versionName = "0.5.0"
        testInstrumentationRunner =
            if (providers.gradleProperty("vaultRealAuthTests").orNull == "true")
                "androidx.test.runner.AndroidJUnitRunner"
            else "com.vault.VaultTestRunner"
    }
    buildFeatures {
        compose = true
        aidl = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    testOptions { animationsDisabled = false }
    sourceSets["androidTest"].assets.directories.add("$projectDir/schemas")
    if (visualHarness) {
        sourceSets["debug"].kotlin.directories.add("src/visual/java")
        sourceSets["debug"].manifest.srcFile("src/visual/AndroidManifest.xml")
        // Deliberately refuse a release capture build; normal release never contains this harness.
        require(gradle.startParameter.taskNames.none { it.contains("Release", ignoreCase = true) })
    }
    lint { abortOnError = true }
    packaging { resources.excludes += setOf("META-INF/AL2.0", "META-INF/LGPL2.1") }
}

kotlin { compilerOptions { jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17 } }

ksp { arg("room.schemaLocation", "$projectDir/schemas") }

dependencies {
    // Align JSON/core for Room migration testing and AGP consistent resolution.
    implementation(platform(libs.serialization.bom))
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)
    implementation(libs.tink.android)
    androidTestImplementation(libs.room.testing)
    androidTestImplementation(libs.uiautomator)
    implementation(libs.androidx.core)
    implementation(libs.androidx.biometric)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime)
    implementation(libs.androidx.lifecycle.viewmodel)
    implementation(libs.androidx.navigation)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.preview)
    implementation(libs.coroutines.android)
    debugImplementation(libs.compose.tooling)
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.junit)
    androidTestImplementation(libs.compose.test)
}
