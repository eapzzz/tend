import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

android {
    namespace = "io.github.eapzzz.tend"
    compileSdk { version = release(37) { minorApiLevel = 2 } }

    defaultConfig {
        applicationId = "io.github.eapzzz.tend"
        minSdk = 31 // RenderEffect blur for the glass capsule
        targetSdk = 37
        // F-Droid offers an update only when versionCode grows, so every build takes its build time.
        val built = ZonedDateTime.now(ZoneId.of("Europe/Warsaw"))
        versionCode = (built.toEpochSecond() - 1_767_222_000).toInt() // seconds since 2026-01-01 00:00 Warsaw
        versionName = "0.8.1 (" + built.format(DateTimeFormatter.ofPattern("d.MM HH:mm")) + ")"
    }

    // The release key stays outside the repo; its path and passwords live in the gitignored local.properties.
    val tendKeys = Properties().apply { rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use(::load) }
    signingConfigs {
        if (tendKeys.getProperty("tend.storeFile") != null) create("release") {
            storeFile = file(tendKeys.getProperty("tend.storeFile"))
            storePassword = tendKeys.getProperty("tend.storePassword")
            keyAlias = tendKeys.getProperty("tend.keyAlias")
            keyPassword = tendKeys.getProperty("tend.storePassword")
        }
    }
    buildTypes {
        // Installs next to the real app, so it can hold synthetic data without touching the owner's.
        // x86_64 is the emulator; the map engine is native code, so each ABI adds about 11 MB.
        debug { applicationIdSuffix = ".dev"; ndk { abiFilters += listOf("arm64-v8a", "x86_64") } }
        release {
            ndk { abiFilters += "arm64-v8a" }
            signingConfig = signingConfigs.findByName("release")
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { compose = true }
}

kotlin { compilerOptions { jvmTarget.set(JvmTarget.JVM_17) } }

dependencies {
    implementation(project(":core"))
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.compose.icons)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.core.ktx)
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)
    implementation(libs.work.runtime)
    implementation(libs.material.color)
    implementation(libs.okhttp)
    implementation(libs.glance.appwidget)
    implementation(libs.glance.material3)
    implementation(libs.coil.compose)
    implementation(libs.coil.okhttp)
    implementation(libs.maplibre)
}
