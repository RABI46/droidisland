import java.io.FileInputStream
import java.util.Properties
import java.security.KeyStore
import java.security.MessageDigest
import java.util.HexFormat

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.compose.compiler)
  alias(libs.plugins.kotlin.serialization)
}

val signingPropertiesFile = rootProject.file("keystore.properties")
val releaseProperties = Properties().apply {
    if (signingPropertiesFile.isFile) FileInputStream(signingPropertiesFile).use { load(it) }
}
val releaseStore = releaseProperties.getProperty("storeFile")?.takeIf(String::isNotBlank)?.let(rootProject::file)
val releaseStorePassword = releaseProperties.getProperty("storePassword").orEmpty()
val releaseAlias = releaseProperties.getProperty("keyAlias").orEmpty()
val releaseKeyPassword = releaseProperties.getProperty("keyPassword").orEmpty()
val hasReleaseSigning = releaseStore?.isFile == true &&
    listOf(releaseStorePassword, releaseAlias, releaseKeyPassword).all(String::isNotBlank)
val expectedReleaseCertificate = "9bdb8683d2d6122b005330bc000dafa8f6f933135568f0ba004104b35bfb396e"

tasks.matching { it.name == "preReleaseBuild" }.configureEach {
    doFirst {
        check(hasReleaseSigning) {
            "Release signing is missing. Configure the original DroidIsland release key locally; debug signing is forbidden."
        }
        val password = releaseStorePassword.toCharArray()
        try {
            val store = KeyStore.getInstance(checkNotNull(releaseStore), password)
            val cert = checkNotNull(store.getCertificate(releaseAlias)) { "Release certificate is missing" }
            val digest = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(cert.encoded))
            check(digest == expectedReleaseCertificate) { "Release key does not match the published DroidIsland certificate" }
        } finally {
            password.fill('\u0000')
        }
    }
}

android {
    namespace = "com.droidisland.app"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.droidisland.app"
        minSdk = 29
        targetSdk = 36
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        versionCode = 17
        versionName = "1.7.0"
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = releaseStore
                storePassword = releaseStorePassword
                keyAlias = releaseAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        debug {
            // An independent test APK; never replaces or publishes the signed stable application.
            applicationIdSuffix = ".alpha31test"
            versionNameSuffix = "-test"
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.findByName("release")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    base {
        archivesName.set("Droidisland")
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
      compose = true
      aidl = false
      buildConfig = false
      shaders = false
    }

    lint {
        // English and French are maintained; other locales intentionally use
        // Android's default English fallback for untranslated strings.
        warning += "MissingTranslation"
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }

    packaging {
      resources {
        excludes += "/META-INF/{AL2.0,LGPL2.1}"
      }
    }
}

kotlin {
    jvmToolchain(17)
}

dependencies {
  val composeBom = platform(libs.androidx.compose.bom)
  implementation(composeBom)
  androidTestImplementation(composeBom)

  // Core Android dependencies
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.activity.compose)

  // Arch Components
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.viewmodel.compose)

  // Compose
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.androidx.datastore.preferences)
  // Tooling
  debugImplementation(libs.androidx.compose.ui.tooling)
  // Instrumented tests
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  debugImplementation(libs.androidx.compose.ui.test.manifest)

  // Local tests: jUnit, coroutines, Android runner
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)

  // Instrumented tests: jUnit rules and runners
  androidTestImplementation(libs.androidx.test.core)
  androidTestImplementation(libs.androidx.test.ext.junit)
  androidTestImplementation(libs.androidx.test.runner)
  androidTestImplementation(libs.androidx.test.espresso.core)

  // Navigation
  implementation(libs.androidx.navigation3.ui)
  implementation(libs.androidx.navigation3.runtime)
  implementation(libs.androidx.lifecycle.viewmodel.navigation3)

  // Offline QR decoder (no remote service).
  implementation("com.google.zxing:core:3.5.3")

  // Shizuku
  implementation("dev.rikka.shizuku:api:13.1.5")
  implementation("dev.rikka.shizuku:provider:13.1.5")
}
