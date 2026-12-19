import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    jvm { compilerOptions { jvmTarget.set(JvmTarget.JVM_17) } }
    // The web app (stage 4) consumes this as a JS module; browser() and @JsExport arrive with it.
    js { nodejs(); binaries.library() }

    sourceSets {
        commonMain.dependencies {
            api(libs.kotlinx.serialization.json)
            api(libs.kotlinx.datetime)
        }
        commonTest.dependencies { implementation(kotlin("test")) }
        // Named zones on JS; 2.22.0 is the newest that accepts the @js-joda/core 3.2 kotlinx-datetime ships.
        jsTest.dependencies { npm("@js-joda/timezone", "2.22.0") }
    }
}

// Node.js comes from the repository declared in settings.gradle.kts.
plugins.withType<org.jetbrains.kotlin.gradle.targets.js.nodejs.NodeJsPlugin> {
    the<org.jetbrains.kotlin.gradle.targets.js.nodejs.NodeJsEnvSpec>().downloadBaseUrl.set(null as String?)
}
