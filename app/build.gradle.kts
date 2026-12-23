import com.android.build.api.artifact.SingleArtifact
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
            // Robolectric (screenshot and contract tests) needs the merged resources and manifest.
            isIncludeAndroidResources = true
            all {
                // Screenshots and formatted dates must not depend on where the tests run.
                it.systemProperty("user.timezone", "UTC")
                it.systemProperty("user.language", "en")
                it.systemProperty("user.country", "US")
                it.systemProperty("robolectric.pixelCopyRenderMode", "hardware")
                providers.gradleProperty("screenshots.filter").orNull?.let { filter -> it.systemProperty("screenshots.filter", filter) }
                it.maxHeapSize = "3g"
                // AndroidContractTest: -PupdateContract rewrites app/contract instead of checking it.
                it.systemProperty("contract.update", providers.gradleProperty("updateContract").isPresent.toString())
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

/**
 * The release build's merged manifest (app ID, version, SDK levels, permissions, components and
 * whatever libraries merge in), pinned to app/contract/AndroidManifest.release.xml: KMP
 * migration rail R4, with AndroidContractTest. -PupdateContract rewrites the file instead; a
 * person reviews that diff, agents never make it (see CLAUDE.md).
 */
abstract class VerifyAndroidContract : DefaultTask() {
    @get:InputFile
    abstract val mergedManifest: RegularFileProperty

    @get:Internal
    abstract val contractFile: RegularFileProperty

    @get:Input
    abstract val update: Property<Boolean>

    @TaskAction
    fun verify() {
        val actual = mergedManifest.get().asFile.readText()
        val contract = contractFile.get().asFile
        if (update.get()) {
            contract.parentFile.mkdirs()
            contract.writeText(actual)
            return
        }
        check(contract.exists()) { "${contract.path} is missing: run with -PupdateContract" }
        if (contract.readText() != actual) {
            throw GradleException(
                "The release manifest no longer matches ${contract.path}. If that's intended, rerun with " +
                    "-PupdateContract and have a person review the diff.\n--- expected\n${contract.readText()}\n--- actual\n$actual",
            )
        }
    }
}

androidComponents {
    onVariants(selector().withBuildType("release")) { variant ->
        tasks.register<VerifyAndroidContract>("verifyReleaseAndroidContract") {
            group = "verification"
            description = "Checks the release manifest against app/contract (KMP migration rail R4)"
            mergedManifest.set(variant.artifacts.get(SingleArtifact.MERGED_MANIFEST))
            contractFile.set(layout.projectDirectory.file("contract/AndroidManifest.release.xml"))
            update.set(providers.gradleProperty("updateContract").isPresent)
            // Never up to date: the contract file isn't an input, so that a missing one fails.
            outputs.upToDateWhen { false }
        }
    }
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
