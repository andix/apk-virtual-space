// Engine virtualisasi: fork NewBlackbox (Apache-2.0, lihat ENGINE-LICENSE-Apache-2.0.txt)
plugins {
    id("com.android.library")
}

android {
    namespace = "top.niunaijun.blackbox"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }
    ndkVersion = "29.0.13846066"

    defaultConfig {
        minSdk = 24
        consumerProguardFiles("consumer-rules.pro")
    }

    buildFeatures {
        aidl = true
        buildConfig = false
    }
    aidlPackagedList += listOf("android/app/IServiceConnection.aidl", "android/accounts/IAccountManagerResponse.aidl")

    externalNativeBuild {
        ndkBuild { path = file("src/main/cpp/Android.mk") }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }
}

tasks.withType<JavaCompile>().configureEach {
    options.compilerArgs.addAll(listOf("-Xlint:-deprecation", "-Xlint:-unchecked", "-Xlint:-rawtypes"))
}

// Hapus baris komentar AIDL "Using: ..." (backslash di path bisa dibaca sebagai unicode escape)
tasks.matching { it.name.startsWith("compile") && it.name.endsWith("JavaWithJavac") }.configureEach {
    doFirst {
        val aidlOut = layout.buildDirectory.dir("generated/aidl_source_output_dir").get().asFile
        if (aidlOut.exists()) aidlOut.walkTopDown().filter { it.name.endsWith(".java") }.forEach { f ->
            val t = f.readText()
            if (t.contains(" * Using:")) f.writeText(t.replace(Regex("(?m)^ \\* Using:.*$"), ""))
        }
    }
}

dependencies {
    implementation(project(":black-reflection"))
    annotationProcessor(project(":compiler"))
    implementation("androidx.core:core:1.19.1")
    implementation("androidx.annotation:annotation:1.9.1")
    implementation("com.github.tiann:FreeReflection:3.2.2")
}
