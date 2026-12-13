import java.util.Properties

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.compose.compiler)
  alias(libs.plugins.kotlin.serialization)
}

val releaseProperties = Properties().apply {
  val propsFile = rootProject.file("release.properties")
  if (propsFile.exists()) {
    propsFile.inputStream().use { load(it) }
  }
}

val testAdmobAppId = "ca-app-pub-3940256099942544~3347511713"
val testAdmobRewardedId = "ca-app-pub-3940256099942544/5224354917"

val releaseAdmobAppId = releaseProperties.getProperty("ADMOB_APP_ID")?.trim()
  ?.takeIf { it.isNotEmpty() } ?: testAdmobAppId
val releaseAdmobRewardedId = releaseProperties.getProperty("ADMOB_REWARDED_AD_UNIT_ID")?.trim()
  ?.takeIf { it.isNotEmpty() } ?: testAdmobRewardedId
val privacyPolicyUrl = releaseProperties.getProperty("PRIVACY_POLICY_URL")?.trim().orEmpty()

android {
  namespace = "com.example.dumbphone"
  compileSdk = 36
  defaultConfig {
    applicationId = "dev.uvaram.dumbphone"
    minSdk = 26
    targetSdk = 36
    versionCode = 1
    versionName = "1.0"
    buildConfigField(
      "String",
      "PRIVACY_POLICY_URL",
      "\"${privacyPolicyUrl.replace("\"", "\\\"")}\"",
    )
  }

  signingConfigs {
    val keystoreFile = releaseProperties.getProperty("KEYSTORE_FILE")?.trim().orEmpty()
    val keystorePassword = releaseProperties.getProperty("KEYSTORE_PASSWORD")?.trim().orEmpty()
    val keyAliasValue = releaseProperties.getProperty("KEY_ALIAS")?.trim().orEmpty()
    val keyPasswordValue = releaseProperties.getProperty("KEY_PASSWORD")?.trim().orEmpty()
    if (keystoreFile.isNotEmpty() &&
      keystorePassword.isNotEmpty() &&
      keyAliasValue.isNotEmpty() &&
      keyPasswordValue.isNotEmpty() &&
      rootProject.file(keystoreFile).exists()
    ) {
      create("release") {
        storeFile = rootProject.file(keystoreFile)
        storePassword = keystorePassword
        keyAlias = keyAliasValue
        keyPassword = keyPasswordValue
      }
    }
  }

  buildTypes {
    debug {
      manifestPlaceholders["admobAppId"] = testAdmobAppId
      buildConfigField("String", "ADMOB_REWARDED_AD_UNIT_ID", "\"$testAdmobRewardedId\"")
    }
    release {
      isMinifyEnabled = true
      isShrinkResources = true
      signingConfig = signingConfigs.findByName("release")
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      manifestPlaceholders["admobAppId"] = releaseAdmobAppId
      buildConfigField("String", "ADMOB_REWARDED_AD_UNIT_ID", "\"$releaseAdmobRewardedId\"")
      ndk {
        debugSymbolLevel = "FULL"
      }
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }
  buildFeatures {
    compose = true
    aidl = false
    buildConfig = true
    shaders = false
  }

  packaging {
    resources {
      excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
  }
}

gradle.taskGraph.whenReady {
  val runningRelease = allTasks.any { it.name.contains("Release") }
  if (runningRelease &&
    (releaseAdmobAppId.startsWith("ca-app-pub-3940256099942544") ||
      releaseAdmobRewardedId.startsWith("ca-app-pub-3940256099942544"))
  ) {
    logger.warn(
      """
      ========================================================================
      WARNING: Release build is using Google TEST AdMob IDs!
      Replace ADMOB_APP_ID and ADMOB_REWARDED_AD_UNIT_ID in release.properties
      with your production AdMob IDs before uploading to Google Play Store.
      ========================================================================
      """.trimIndent(),
    )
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
  implementation(libs.androidx.fragment)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.activity.compose)

  // Arch Components & Persistence
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.datastore.preferences)
  implementation(libs.androidx.work.runtime.ktx)
  implementation(libs.play.services.ads)
  implementation(libs.user.messaging.platform)

  // Compose
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.compose.material3)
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
}
