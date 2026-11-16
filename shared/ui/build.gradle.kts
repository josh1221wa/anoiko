import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kmp.library)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.compose.compiler)
}

// Literata and Inter (both SIL OFL, see third_party/fonts) live in src/commonMain/composeResources/font.
compose.resources {
    packageOfResClass = "app.anoiko.ui.resources"
    generateResClass = always
}

kotlin {
    // The iOS target is added when iOS work starts; the same composables will run there.
    android {
        namespace = "app.anoiko.ui"
        compileSdk = libs.versions.android.compileSdk.get().toInt()
        minSdk = libs.versions.android.minSdk.get().toInt()
        // Compose resources (the bundled fonts) are packaged as Android assets.
        androidResources { enable = true }
        withHostTestBuilder {}.configure {}
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
    }

    compilerOptions {
        optIn.add("kotlin.time.ExperimentalTime")
    }

    sourceSets {
        commonMain.dependencies {
            api(project(":shared:core"))
            api(libs.compose.runtime)
            api(libs.compose.foundation)
            api(libs.compose.material3)
            api(libs.compose.ui)
            implementation(libs.compose.resources)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
        }
    }
}

// design/wall-by-day.html is generated from the app's own wall code by WallPreviewTest.
// Regenerate it with: ./gradlew :shared:ui:testAndroidHostTest -PupdateDesign=true
tasks.withType<Test>().configureEach {
    systemProperty("anoiko.designDir", rootProject.file("design").absolutePath)
    providers.gradleProperty("updateDesign").orNull?.let { systemProperty("anoiko.updateDesign", it) }
    inputs.files(rootProject.file("design/wall-by-day.template.html"), rootProject.file("design/wall-by-day.html"))
}
