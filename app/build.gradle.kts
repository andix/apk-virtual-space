import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

// ID tes resmi Google, dipakai build debug
val testAppId = "ca-app-pub-3940256099942544~3347511713"
val testBannerId = "ca-app-pub-3940256099942544/9214589741"

// ID asli dibaca dari admob.properties (tidak di-commit)
val admob = Properties().apply {
    val f = rootProject.file("admob.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
val releaseAppId: String? = admob.getProperty("admobAppId")?.takeIf { it.isNotBlank() }
val releaseBannerId: String? = admob.getProperty("admobBannerId")?.takeIf { it.isNotBlank() }
val allowTestAds = providers.gradleProperty("allowTestAds").orNull == "true"
val releaseRequested = gradle.startParameter.taskNames.any { it.contains("Release") }
if (releaseRequested && !allowTestAds && (releaseAppId == null || releaseBannerId == null)) {
    throw GradleException("admob.properties belum diisi. Untuk uji coba saja: -PallowTestAds=true")
}

val debugAbi = providers.gradleProperty("debugAbi").orNull ?: "arm64-v8a"
val ksPath: String? = System.getenv("APK_KEYSTORE_PATH")

android {
    namespace = "com.aisuma.virtualspace"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "com.aisuma.virtualspace"
        minSdk = 24
        // Engine virtualisasi (BlackBox) hanya stabil dengan targetSdk 28:
        // aturan runtime targetSdk >= 29 (W^X, dex read-only, dll.) merusak app virtual.
        // Konsekuensi: APK hanya untuk sideload, tidak bisa diterima Play Store.
        targetSdk = 28
        versionCode = 1
        versionName = "1.0.0"
        externalNativeBuild { cmake { arguments += "-DANDROID_STL=c++_shared" } }
    }

    externalNativeBuild {
        cmake { path = file("src/main/cpp/CMakeLists.txt") }
    }
    ndkVersion = "29.0.13846066"

    packaging {
        // engine membaca .so dari nativeLibraryDir
        jniLibs { useLegacyPackaging = true }
    }

    signingConfigs {
        if (ksPath != null) create("release") {
            storeFile = file(ksPath)
            storePassword = System.getenv("APK_KEYSTORE_PASS")
            keyAlias = System.getenv("APK_KEY_ALIAS")
            keyPassword = System.getenv("APK_KEYSTORE_PASS")
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            manifestPlaceholders["appLabel"] = ".Virtual Space"
            manifestPlaceholders["admobAppId"] = testAppId
            buildConfigField("String", "ADMOB_BANNER_ID", "\"$testBannerId\"")
            // satu APK satu ABI: arm64-v8a (HP / pre-release) atau x86_64 (emulator)
            ndk { abiFilters += debugAbi }
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            manifestPlaceholders["appLabel"] = "Virtual Space"
            manifestPlaceholders["admobAppId"] = releaseAppId ?: testAppId
            buildConfigField("String", "ADMOB_BANNER_ID", "\"${releaseBannerId ?: testBannerId}\"")
            // AAB produksi: ARMv8 + x86_64, tanpa ARMv7
            ndk { abiFilters += listOf("arm64-v8a", "x86_64") }
            signingConfig = signingConfigs.findByName("release")
        }
    }

    lint {
        // targetSdk 28 disengaja (engine virtualisasi); APK untuk sideload, bukan Play
        disable += "ExpiredTargetSdkVersion"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(project(":Bcore"))
    val composeBom = platform("androidx.compose:compose-bom:2026.11.01")
    implementation(composeBom)
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.core:core-ktx:1.19.1")
    implementation("androidx.core:core-splashscreen:1.2.0")
    implementation("androidx.fragment:fragment:1.9.1") // timpa versi lama bawaan play-services

    implementation("com.google.android.gms:play-services-ads:25.5.0")
    implementation("com.google.android.ump:user-messaging-platform:4.0.0")
    implementation("com.google.android.play:app-update-ktx:2.1.0")
}
