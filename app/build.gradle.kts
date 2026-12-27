plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "freewill.app"
    compileSdk { version = release(37) { minorApiLevel = 2 } }

    defaultConfig {
        applicationId = "io.github.abnormisdictum.freewill.phone"
        minSdk = 29
        targetSdk = 37
        versionCode = providers.gradleProperty("versionCode").orNull?.toInt() ?: 1
        versionName = providers.gradleProperty("versionName").orNull
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            // The tests on a phone reach into the app, so -PwithTests builds it without leaving out what only they use.
            isMinifyEnabled = !providers.gradleProperty("withTests").isPresent
            isShrinkResources = isMinifyEnabled
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // GitHub signs with the real key, in a job that runs none of this code.
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    testBuildType = "release"
    buildFeatures { compose = true; buildConfig = true }
    testOptions { unitTests.isIncludeAndroidResources = true }
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }
    lint { checkDependencies = true }
}

dependencies {
    implementation(project(":contracts"))
    rootDir.resolve("modules").listFiles { file -> file.isDirectory }!!.sorted().forEach { implementation(project(":modules:${it.name}")) }
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20261213")
    testImplementation("org.robolectric:robolectric:4.18.1")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
}
