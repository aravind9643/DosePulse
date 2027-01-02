plugins {
    id("io.aravind9643.android-app") version "1.1.0"
    alias(core.plugins.ksp)
}

coreApp {
    fileName = "MedTrack"
}

android {
    namespace = "io.aravind9643.medtrack"

    defaultConfig {
        // This ID must never change: Android would treat it as a different app, and people would lose updates
        // and their data.
        applicationId = "io.aravind9643.medtrack"
        versionCode = 2
        versionName = "1.1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    testOptions {
        unitTests.all {
            it.maxHeapSize = "2g"
            it.maxParallelForks = 3
            // CI only shows the console, so failures print in full there.
            it.testLogging { exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL }
            it.systemProperty("robolectric.graphicsMode", "NATIVE")
            it.systemProperty("robolectric.pixelCopyRenderMode", "hardware")
        }
    }

    lint {
        abortOnError = false
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
    arg("room.generateKotlin", "true")
}

dependencies {
    implementation(core.core.ui)
    implementation(core.core.update)
    implementation(core.core.format)
    implementation(core.core.lock)

    implementation(core.androidx.core.ktx)
    implementation(core.androidx.appcompat)
    implementation(core.androidx.activity.compose)
    implementation(core.androidx.lifecycle.runtime.ktx)
    implementation(core.androidx.lifecycle.runtime.compose)
    implementation(core.androidx.lifecycle.viewmodel.compose)

    implementation(platform(core.compose.bom))
    implementation(core.compose.ui)
    implementation(core.compose.ui.graphics)
    implementation(core.compose.ui.tooling.preview)
    implementation(core.compose.material3)
    implementation(core.compose.foundation)
    implementation(core.compose.animation)

    implementation(core.androidx.room.runtime)
    implementation(core.androidx.room.ktx)
    ksp(core.androidx.room.compiler)

    implementation(core.androidx.glance.appwidget)
    implementation(core.androidx.glance.material3)

    testImplementation(core.junit)
    testImplementation(core.robolectric)
    testImplementation(platform(core.compose.bom))
    testImplementation(core.compose.ui.test.junit4)
    debugImplementation(core.compose.ui.test.manifest)
    debugImplementation(core.compose.ui.tooling)
}
