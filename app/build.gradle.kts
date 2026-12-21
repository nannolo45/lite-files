plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Release key: CI decrypts signing/release.jks.enc with the SIGNING_PASSPHRASE secret
// (which is also the keystore password). Without it, builds fall back to the debug key.
val ksPass: String? = System.getenv("LF_PASS")?.takeIf { it.isNotEmpty() }
val ksFile = rootProject.file("signing/release.jks")

android {
    namespace = "dev.litefiles"
    compileSdk = 36
    // With the runner's NDK, native libraries (the 7-Zip engine) ship stripped of debug symbols: ~5 MB smaller.
    (System.getenv("ANDROID_NDK_LATEST_HOME") ?: System.getenv("ANDROID_NDK_HOME"))?.let { File(it) }?.takeIf { it.isDirectory }?.let { ndk ->
        val revision = File(ndk, "source.properties").takeIf { it.isFile }?.readLines()
            ?.firstOrNull { it.startsWith("Pkg.Revision") }?.substringAfter('=')?.trim()
        if (revision != null) { ndkPath = ndk.path; ndkVersion = revision }
    }

    defaultConfig {
        applicationId = "dev.litefiles"
        minSdk = 26
        targetSdk = 36
        versionCode = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()
        versionName = "0.21.${System.getenv("GITHUB_RUN_NUMBER") ?: "0"}"
        // The 7-Zip engine (RAR, 7z ...) is native: ship only the 64-bit ARM build that phones use.
        ndk { abiFilters += "arm64-v8a" }
    }

    signingConfigs {
        if (ksFile.exists() && ksPass != null) {
            create("release") {
                storeFile = ksFile
                storePassword = ksPass
                keyAlias = "litefiles"
                keyPassword = ksPass
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { compose = true }
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }
    packaging {
        // Compress native code in the APK (smaller download) instead of storing it page-aligned.
        jniLibs.useLegacyPackaging = true
        resources.excludes += setOf("/META-INF/{AL2.0,LGPL2.1}", "/META-INF/versions/*/OSGI-INF/MANIFEST.MF", "/META-INF/*.SF", "/META-INF/*.DSA", "/META-INF/*.RSA", "DebugProbesKt.bin", "kotlin-tooling-metadata.json")
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2025.07.00")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.2")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.2")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.ui:ui")
    // Network storage: SMB (NAS / Windows shares), SFTP, WebDAV
    implementation("com.hierynomus:smbj:0.14.0")
    implementation("com.github.mwiede:jsch:2.28.9")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    // Archives beyond zip: 7-Zip engine (RAR 4/5 and volumes, 7z, tar, gz, bz2, ISO, CAB ...) and xz/lzma
    implementation("com.sorrowblue.sevenzipjbinding:7-Zip-JBinding-4Android:16.02-2.4")
    implementation("org.tukaani:xz:1.10")
}

kotlin {
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
}
