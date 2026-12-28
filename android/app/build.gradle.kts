plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
}

android {
    namespace = "nafa.nekolabs.saku"
    compileSdk { version = release(37) { minorApiLevel = 1 } }
    defaultConfig {
        applicationId = "nafa.nekolabs.saku"
        minSdk = 26
        targetSdk = 37
        versionCode = 2
        versionName = "0.2.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    // The release key is never in the repository; CI passes it through the environment.
    val keystore = System.getenv("SAKU_KEYSTORE_FILE")
    signingConfigs {
        if (keystore != null) create("release") {
            storeFile = file(keystore)
            storePassword = System.getenv("SAKU_KEYSTORE_PASSWORD")
            keyAlias = "saku"
            keyPassword = System.getenv("SAKU_KEYSTORE_PASSWORD")
        }
    }
    // Only for testing the minified build on an x86_64 emulator.
    val emulatorAbi = providers.gradleProperty("emulatorAbi").isPresent
    buildTypes {
        debug { ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64") } }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            ndk { abiFilters += listOfNotNull("arm64-v8a", "armeabi-v7a", "x86_64".takeIf { emulatorAbi }) }
            signingConfig = signingConfigs.findByName(if (emulatorAbi) "debug" else "release")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { compose = true }
    lint { textReport = true }
}

dependencies {
    implementation(project(":core:ffi"))
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.material3)
    implementation(libs.activity.compose)
    implementation(libs.camera.camera2)
    implementation(libs.camera.view)
    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test)
    androidTestImplementation(libs.test.runner)
    androidTestImplementation(libs.test.junit)
    debugImplementation(platform(libs.compose.bom))
    debugImplementation(libs.compose.ui.test.manifest)
}
