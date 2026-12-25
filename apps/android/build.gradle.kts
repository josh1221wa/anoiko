import java.util.Properties

plugins {
    // AGP 9 compiles Kotlin itself ("built-in Kotlin"); only the Compose compiler plugin is added.
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
}

// Release signing (see RELEASING.md): environment variables first, then keystore.properties in the
// repository folder, which Git ignores. Without them everything still builds; the release APK is unsigned.
val signingFile = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

fun signingValue(variable: String, property: String): String? =
    (providers.environmentVariable(variable).orNull ?: signingFile.getProperty(property))?.takeIf { it.isNotBlank() }

val releaseStoreFile = signingValue("ANOIKO_KEYSTORE_FILE", "storeFile")
val releaseStorePassword = signingValue("ANOIKO_KEYSTORE_PASSWORD", "storePassword")
val releaseKeyAlias = signingValue("ANOIKO_KEY_ALIAS", "keyAlias")
val canSignRelease = releaseStoreFile != null && releaseStorePassword != null && releaseKeyAlias != null

android {
    // Placeholder until the final app ID is chosen (it can't change after a Play Store release).
    namespace = "app.anoiko.android"
    compileSdk = libs.versions.android.compileSdk.get().toInt()

    defaultConfig {
        applicationId = "app.anoiko"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = 1
        versionName = "0.1.0"
    }

    signingConfigs {
        if (canSignRelease) {
            create("release") {
                storeFile = rootProject.file(releaseStoreFile!!)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = signingValue("ANOIKO_KEY_PASSWORD", "keyPassword") ?: releaseStorePassword
            }
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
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
}

// The privacy policy is shown in Settings › About, so PRIVACY.md itself goes into the app's assets.
abstract class CopyPrivacyPolicy : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val policy: RegularFileProperty

    @get:OutputDirectory
    abstract val assets: DirectoryProperty

    @TaskAction
    fun copy() {
        policy.get().asFile.copyTo(assets.get().file("PRIVACY.md").asFile, overwrite = true)
    }
}

val privacyPolicyFile = rootProject.layout.projectDirectory.file("PRIVACY.md")
val copyPrivacyPolicy = tasks.register<CopyPrivacyPolicy>("copyPrivacyPolicy") { policy.set(privacyPolicyFile) }

androidComponents.onVariants { variant ->
    variant.sources.assets?.addGeneratedSourceDirectory(copyPrivacyPolicy, CopyPrivacyPolicy::assets)
}

tasks.withType<Test>().configureEach {
    inputs.file(privacyPolicyFile)
    systemProperty("anoiko.privacyPolicy", privacyPolicyFile.asFile.absolutePath)
}

kotlin {
    compilerOptions {
        optIn.add("kotlin.time.ExperimentalTime")
    }
}

dependencies {
    implementation(project(":shared:ui"))
    implementation(libs.androidx.activity.compose)
    // FragmentActivity is what the system fingerprint/PIN prompt needs.
    implementation(libs.androidx.fragment.ktx)
    implementation(libs.androidx.biometric)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.kotlin.test.junit)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
