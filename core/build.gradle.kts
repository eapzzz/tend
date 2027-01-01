import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    jvm { compilerOptions { jvmTarget.set(JvmTarget.JVM_17) } }
    // web/ imports the library distribution; Bridge.kt is its surface.
    js { nodejs(); useEsModules(); binaries.library() }

    sourceSets {
        commonMain.dependencies {
            api(libs.kotlinx.serialization.json)
            api(libs.kotlinx.datetime)
        }
        // Collecting the lists of cash machines, the same on a server and on a phone.
        jvmMain.dependencies { implementation(libs.kotlinx.coroutines.core) }
        commonTest.dependencies { implementation(kotlin("test")) }
        // Named zones on JS; 2.22.0 is the newest that accepts the @js-joda/core 3.2 kotlinx-datetime ships.
        jsTest.dependencies { npm("@js-joda/timezone", "2.22.0") }
    }
}

// Node.js comes from the repository declared in settings.gradle.kts.
plugins.withType<org.jetbrains.kotlin.gradle.targets.js.nodejs.NodeJsPlugin> {
    the<org.jetbrains.kotlin.gradle.targets.js.nodejs.NodeJsEnvSpec>().downloadBaseUrl.set(null as String?)
}
