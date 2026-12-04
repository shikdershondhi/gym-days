plugins {
    alias(libs.plugins.android)
    alias(libs.plugins.compose)
    alias(libs.plugins.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.ktlint)
}

android {
    namespace = "com.gymdays.app"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }
    defaultConfig {
        applicationId = "com.gymdays.app"
        minSdk = 26
        targetSdk = 37
        versionCode = 3
        versionName = "1.2.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    // Release signing is applied only when all four env vars are set (CI release job or an
    // owner's local shell). Otherwise assembleRelease yields an unsigned APK. Never hardcode secrets.
    val releaseSigningEnv =
        listOf(
            "GYMDAYS_KEYSTORE_PATH",
            "GYMDAYS_KEYSTORE_PASSWORD",
            "GYMDAYS_KEY_ALIAS",
            "GYMDAYS_KEY_PASSWORD",
        ).associateWith { System.getenv(it) }
    val releaseSigningReady = releaseSigningEnv.values.all { !it.isNullOrBlank() }
    if (releaseSigningReady) {
        signingConfigs.create("release") {
            storeFile = file(releaseSigningEnv.getValue("GYMDAYS_KEYSTORE_PATH")!!)
            storePassword = releaseSigningEnv.getValue("GYMDAYS_KEYSTORE_PASSWORD")
            keyAlias = releaseSigningEnv.getValue("GYMDAYS_KEY_ALIAS")
            keyPassword = releaseSigningEnv.getValue("GYMDAYS_KEY_PASSWORD")
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (releaseSigningReady) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }
    buildFeatures {
        buildConfig = true
        compose = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    sourceSets["androidTest"].assets.directories.add("schemas")
    testOptions.unitTests.isIncludeAndroidResources = true
}

// Hilt 2.61 reads Kotlin metadata during both KSP and its Java aggregation task.
configurations.configureEach {
    resolutionStrategy.eachDependency {
        if (requested.group == "org.jetbrains.kotlin" && requested.name == "kotlin-metadata-jvm") {
            useVersion(libs.versions.kotlin.get())
        }
    }
}

ksp {
    arg("room.schemaLocation", file("schemas").absolutePath)
}

dependencies {
    implementation(platform(libs.bom))
    androidTestImplementation(platform(libs.bom))
    implementation(libs.material)
    implementation(libs.nav)
    implementation(libs.activity)
    implementation(libs.core)
    implementation(libs.hilt)
    implementation(libs.room)
    implementation(libs.roomKtx)
    implementation(libs.datastore)
    implementation(libs.coil)
    implementation(libs.coilNetwork)
    implementation(libs.json)
    implementation(libs.coroutines)
    implementation(libs.youtube)
    ksp(libs.hiltCompiler)
    ksp(libs.roomCompiler)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.turbine)
    testImplementation(libs.roomTesting)
    testImplementation(libs.coroutinesTest)
    androidTestImplementation(libs.runner)
    androidTestImplementation(libs.ext)
    androidTestImplementation(libs.uiTest)
    debugImplementation(libs.uiManifest)
}
