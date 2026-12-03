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
        versionCode = 1
        versionName = "1.0.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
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
