plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
}

android {
  namespace = "com.example"
  compileSdk = 37
  // Compose 1.13.0 (BOM 2026.11.01) needs compile SDK 37.1+ (run #196 failed at
  // :app:checkDebugAarMetadata against android-37.0). AGP's compileSdk is Int,
  // so the minor version goes in compileSdkMinor (added in AGP 8.10.1; this
  // project uses AGP 9.5.3). Together this compiles against android-37.2,
  // which the ubuntu-latest runner image preinstalls.
  compileSdkMinor = 2

  defaultConfig {
    applicationId = "com.SomdattPrajapat.SpLauncher"
    minSdk = 24
    targetSdk = 37
    versionCode = 59
    versionName = "1.38.0"

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

    // v1.38.0: ML Kit QR scanning ships native libs for 4 ABIs; phones
    // only need ARM. Dropping x86/x86_64 keeps the APK ~20 MB smaller.
    ndk {
      abiFilters += listOf("armeabi-v7a", "arm64-v8a")
    }
  }

  // Do not remove or modify these signingConfigs. They are necessary for building, installing,
  // and updating Android apps in AI Studio.
  signingConfigs {
    create("release") {
      val keystorePath = System.getenv("KEYSTORE_PATH") ?: "${rootDir}/my-upload-key.jks"
      storeFile = file(keystorePath)
      storePassword = System.getenv("STORE_PASSWORD")
      keyAlias = "upload"
      keyPassword = System.getenv("KEY_PASSWORD")
    }
    create("debugConfig") {
      storeFile = file("${rootDir}/debug.keystore")
      storePassword = "android"
      keyAlias = "androiddebugkey"
      keyPassword = "android"
    }
  }

  buildTypes {
    release {
      isCrunchPngs = false
      isMinifyEnabled = false
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("release")
    }
    debug {
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("debugConfig")
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
  buildFeatures {
    compose = true
    buildConfig = true
  }
  testOptions { unitTests { isIncludeAndroidResources = true } }
  dependenciesInfo {
    includeInApk = false
    includeInBundle = true
  }
}

dependencies {
  implementation(platform(libs.androidx.compose.bom))
  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.compose.material.icons.core)
  implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.savedstate)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)
  // v1.29.0: QR Scanner — Google's code scanner, no CAMERA permission needed.
  implementation(libs.play.services.code.scanner)
  // §8b: QR gallery scan — bundled ML Kit barcode model (in the APK, so it
  // works offline with no Play Services model download).
  implementation(libs.mlkit.barcode.scanning)
  // v1.30.0: Recharge validity notifications — daily WorkManager check.
  implementation(libs.androidx.work.runtime.ktx)
  // v1.34.0: image wallpapers — Coil loads bundled drawables + gallery
  // photos (downsampled), no new permission.
  implementation(libs.io.coil.kt.coil.compose)

  testImplementation(libs.androidx.compose.ui.test.junit4)
  testImplementation(libs.androidx.core)
  testImplementation(libs.androidx.junit)
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.robolectric)
  androidTestImplementation(platform(libs.androidx.compose.bom))
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  androidTestImplementation(libs.androidx.espresso.core)
  androidTestImplementation(libs.androidx.junit)
  androidTestImplementation(libs.androidx.runner)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
  debugImplementation(libs.androidx.compose.ui.tooling)
}
