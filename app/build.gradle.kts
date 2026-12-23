import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.roborazzi)
}

android {
    namespace = "com.ohmy.zfsync"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.ohmy.zfsync"
        minSdk = 29
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    testOptions {
        unitTests {
            // Robolectric (screenshot tests) needs the merged resources and manifest.
            isIncludeAndroidResources = true
            all {
                // Screenshots and formatted dates must not depend on where the tests run.
                it.systemProperty("user.timezone", "UTC")
                it.systemProperty("user.language", "en")
                it.systemProperty("user.country", "US")
                it.systemProperty("robolectric.pixelCopyRenderMode", "hardware")
                providers.gradleProperty("screenshots.filter").orNull?.let { filter -> it.systemProperty("screenshots.filter", filter) }
                it.maxHeapSize = "3g"
            }
        }
    }
}

// Screenshot tests (KMP migration rail R3): PreviewScreenshotTest renders every @Preview in the
// app and compares it with app/src/test/screenshots, so Android stays pixel-identical while code
// moves to the common modules. Baselines are recorded on CI only (rendering differs between
// operating systems): see .github/workflows/record-screenshots.yml.
roborazzi {
    outputDir.set(file("src/test/screenshots"))
}


kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_17
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.kotlinx.coroutines.android)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.core)
    implementation(libs.coil.compose)
    implementation(libs.androidx.exifinterface)
    implementation(libs.chocosawse.design)
    implementation(project(":core:model"))
    debugImplementation(libs.androidx.ui.tooling)
    // Fake data for previews (the debug source set) and tests; never part of a production release.
    debugImplementation(project(":core:testing"))
    testImplementation(project(":core:testing"))
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.ui.test.junit4)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.roborazzi.compose.preview.scanner.support)
    testImplementation(libs.composable.preview.scanner)
    debugImplementation(libs.androidx.ui.test.manifest)
}
