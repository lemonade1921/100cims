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
        versionCode = 1
        versionName = "0.1.0"
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64") }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }
    buildFeatures { compose = true }
    // The map files are read by byte range straight from the APK, so they must stay uncompressed.
    androidResources { noCompress += "pmtiles"; generateLocaleConfig = true }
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
    val files = listOf("map.pmtiles", "terrain.pmtiles").map { layout.projectDirectory.file("src/main/assets/$it").asFile }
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
