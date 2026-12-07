import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)

}

// Google's public AdMob test ids. Real ids go into ~/.gradle/gradle.properties
// (or this project's local.properties) as admob.<app>.appId / .banner / ...
private val testAds = mapOf(
    "appId" to "ca-app-pub-3940256099942544~3347511713",
    "banner" to "ca-app-pub-3940256099942544/9214589741",
    "interstitial" to "ca-app-pub-3940256099942544/1033173712",
    "rewarded" to "ca-app-pub-3940256099942544/5224354917",
)

private val localProps = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}

private fun prop(name: String): String? =
    (findProperty(name) as String?) ?: localProps.getProperty(name)

private fun adId(key: String, release: Boolean): String =
    if (!release) testAds.getValue(key)
    else prop("admob.gdraw.$key") ?: testAds.getValue(key)

android {
    namespace = "uz.gita.sticker_app"
    compileSdk = 36

    defaultConfig {
        applicationId = "uz.gita.sticker_app"
        minSdk = 26
        targetSdk = 36
        versionCode = 2
        versionName = "2.0.0"
    }

    signingConfigs {
        create("release") {
            val path = prop("upload.gdraw.storeFile") ?: prop("upload.storeFile")
            if (path != null) {
                storeFile = file(path)
                storePassword = prop("upload.gdraw.storePassword") ?: prop("upload.storePassword")
                keyAlias = prop("upload.gdraw.keyAlias") ?: prop("upload.keyAlias")
                keyPassword = prop("upload.gdraw.keyPassword") ?: prop("upload.keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            buildConfigField("String", "AD_BANNER", "\"${adId("banner", false)}\"")
            buildConfigField("String", "AD_INTERSTITIAL", "\"${adId("interstitial", false)}\"")
            buildConfigField("String", "AD_REWARDED", "\"${adId("rewarded", false)}\"")
            manifestPlaceholders["admobAppId"] = adId("appId", false)
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            buildConfigField("String", "AD_BANNER", "\"${adId("banner", true)}\"")
            buildConfigField("String", "AD_INTERSTITIAL", "\"${adId("interstitial", true)}\"")
            buildConfigField("String", "AD_REWARDED", "\"${adId("rewarded", true)}\"")
            manifestPlaceholders["admobAppId"] = adId("appId", true)
            val release = signingConfigs.getByName("release")
            if (release.storeFile != null) signingConfig = release
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    androidResources {
        generateLocaleConfig = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons)
    implementation(libs.androidx.compose.animation)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.splashscreen)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.play.services.ads)
    implementation(libs.ump)
    implementation(libs.coil.compose)

    debugImplementation(libs.androidx.compose.ui.tooling)
    testImplementation(libs.junit)
}
