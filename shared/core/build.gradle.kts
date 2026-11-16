import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kmp.library)
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    // iOS, watchOS and web targets are added when those platforms start.
    android {
        namespace = "app.anoiko.core"
        compileSdk = libs.versions.android.compileSdk.get().toInt()
        minSdk = libs.versions.android.minSdk.get().toInt()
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
            api(libs.kotlinx.datetime)
            api(libs.kotlinx.serialization.json)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
        }
        androidMain.dependencies {
            // Argon2id (pure Java). AES-GCM comes from the platform (javax.crypto).
            implementation(libs.bouncycastle.prov)
        }
    }
}

// Tests read the shared contract (spec/test-vectors, spec/milestones.json) straight from the repo.
tasks.withType<Test>().configureEach {
    systemProperty("anoiko.specDir", rootProject.file("spec").absolutePath)
}
