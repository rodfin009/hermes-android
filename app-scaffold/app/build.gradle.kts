plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}
android {
    namespace = "com.hermes.android"
    compileSdk = 35
    buildToolsVersion = "35.0.0"
    defaultConfig {
        applicationId = "com.hermes.android"
        minSdk = 26
        targetSdk = 28
        // CI passes -PhermesVersionCode/-PhermesVersionName (run_number based)
        versionCode = (project.findProperty("hermesVersionCode") as String?)?.toIntOrNull() ?: 1
        versionName = (project.findProperty("hermesVersionName") as String?) ?: "1.0.0"
        // PRoot binaries are bundled for arm64-v8a (phones) and x86_64
        // (emulators/Chromebooks); RootfsInstaller picks the matching
        // Ubuntu rootfs (arm64/amd64) at runtime. CI may override with
        // -PhermesAbi=... to build a single-ABI APK.
        val hermesAbi = (project.findProperty("hermesAbi") as String?) ?: "arm64-v8a,x86_64"
        ndk { abiFilters += hermesAbi.split(",").map { it.trim() }.filter { it.isNotEmpty() } }
    }
    signingConfigs {
        create("hermes") {
            val ks = System.getenv("ANDROID_KEYSTORE_PATH")
            if (ks != null) {
                storeFile = file(ks)
                storePassword = System.getenv("ANDROID_KEYSTORE_PASSWORD")
                keyAlias = "hermes"
                keyPassword = System.getenv("ANDROID_KEYSTORE_PASSWORD")
            }
        }
    }
    buildTypes {
        debug { if (System.getenv("ANDROID_KEYSTORE_PATH") != null) signingConfig = signingConfigs.getByName("hermes") }
        release {
            // R8 + resource shrinking: drops unused code and, crucially,
            // the ~1600 unreferenced Lucide drawables (only icons named in
            // ui/HermesIcons.kt survive).
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (System.getenv("ANDROID_KEYSTORE_PATH") != null) signingConfig = signingConfigs.getByName("hermes")
        }
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true; buildConfig = true }
    lint {
        // Detector crashes with IncompatibleClassChangeError on current Kotlin/lifecycle combo.
        disable += setOf("NullSafeMutableLiveData", "ExpiredTargetSdkVersion") // targetSdk 28 intentional for PRoot exec, direct distribution not Play
    }
    packaging { resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"; jniLibs { useLegacyPackaging = true } }
}
configurations.all {
    resolutionStrategy {
        force("org.jetbrains.kotlin:kotlin-stdlib:2.0.21")
        force("org.jetbrains.kotlin:kotlin-stdlib-jdk7:2.0.21")
        force("org.jetbrains.kotlin:kotlin-stdlib-jdk8:2.0.21")
    }
}
dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    // Google ربط عبر AuthorizationClient (Play services Identity)
    implementation("com.google.android.gms:play-services-auth:21.5.1")
    implementation("androidx.webkit:webkit:1.12.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    // Professional UI libraries (research/ui-libraries.md)
    // Single icon set: Lucide (drawable resources, referenced only via
    // ui/HermesIcons.kt so R8 resource shrinking can drop the rest).
    implementation("com.composables:icons-lucide-android:2.2.1")
    implementation("com.mikepenz:multiplatform-markdown-renderer-android:0.32.0")
    implementation("com.mikepenz:multiplatform-markdown-renderer-m3:0.32.0")
    implementation("com.airbnb.android:lottie-compose:6.6.0")
    implementation("io.coil-kt.coil3:coil-compose:3.1.0")
    debugImplementation("androidx.compose.ui:ui-tooling")
}
