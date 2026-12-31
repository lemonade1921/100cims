plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "io.github.lemonade1921.centcims"
    compileSdk { version = release(37) { minorApiLevel = 2 } }

    defaultConfig {
        applicationId = "io.github.lemonade1921.centcims"
        minSdk = 26
        targetSdk = 37
        versionCode = 2
        versionName = "1.0.0"
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64") }
    }
    // The signing key never lives in the repository: CI gets it from the secrets (see README.md).
    val keystore = System.getenv("SIGNING_KEYSTORE")
    if (keystore != null) {
        signingConfigs.create("release") {
            storeFile = file(keystore)
            storePassword = System.getenv("SIGNING_PASSWORD")
            keyAlias = "100cims"
            keyPassword = System.getenv("SIGNING_PASSWORD")
        }
    }
    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }
    buildFeatures { compose = true }
    // The map files are read by byte range straight from the APK, so they must stay uncompressed.
    androidResources { noCompress += "pmtiles"; localeFilters += "ca" }
    // Do not embed the dependency list that only Google can decrypt.
    dependenciesInfo { includeInApk = false; includeInBundle = false }
}

kotlin {
    compilerOptions {
        optIn.addAll(
            "androidx.compose.material3.ExperimentalMaterial3Api",
            "androidx.compose.material3.ExperimentalMaterial3ExpressiveApi",
        )
    }
}

val checkMapAssets = tasks.register("checkMapAssets") {
    val files = listOf("map.pmtiles", "relief.pmtiles").map { layout.projectDirectory.file("src/main/assets/$it").asFile }
    doLast {
        files.filterNot { it.exists() }.forEach {
            throw GradleException("Missing ${it.name}. Build the offline map first: see \"Offline map\" in README.md")
        }
    }
}
tasks.named("preBuild") { dependsOn(checkMapAssets) }

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.maplibre)
    implementation(libs.serialization.json)
    debugImplementation(libs.compose.tooling)
    testImplementation(libs.junit)
}
