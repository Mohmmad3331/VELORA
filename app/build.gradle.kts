plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.velora.musicplayer"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.velora.musicplayer"
        minSdk = 29
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
        // Only the app's own languages (the libraries ship dozens of translations).
        resourceConfigurations += listOf("en", "fa")
    }

    // Release signing comes from environment variables (never from files in the repo):
    //   VELORA_KEYSTORE (path to .jks), VELORA_KEYSTORE_PASSWORD, VELORA_KEY_ALIAS, VELORA_KEY_PASSWORD
    // Without them, `assembleRelease` still builds but is signed with the debug key and is NOT publishable.
    val releaseKeystore = System.getenv("VELORA_KEYSTORE")
    signingConfigs {
        if (releaseKeystore != null && file(releaseKeystore).exists()) {
            create("release") {
                storeFile = file(releaseKeystore)
                storePassword = System.getenv("VELORA_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("VELORA_KEY_ALIAS")
                keyPassword = System.getenv("VELORA_KEY_PASSWORD")
            }
        }
    }
    buildTypes {
        release {
            // R8 shrinks code and resources to cut the APK size. Keep rules for the JNI bridge are in proguard-rules.pro;
            // the debug build is never shrunk, so it stays available if the release build misbehaves on some device.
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
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { buildConfig = true }
}

dependencies {
    implementation(project(":core:common"))
    implementation(project(":core:designsystem"))
    implementation(project(":core:database"))
    implementation(project(":core:datastore"))
    implementation(project(":core:media"))
    implementation(project(":core:data"))
    implementation(project(":core:playback"))
    implementation(project(":core:ui"))
    implementation(project(":feature:home"))
    implementation(project(":feature:library"))
    implementation(project(":feature:search"))
    implementation(project(":api:onlinemusic"))
    implementation(project(":feature:playlists"))
    implementation(project(":feature:nowplaying"))
    implementation(project(":feature:settings"))
    implementation(project(":feature:onboarding"))
    implementation(project(":feature:lyrics"))
    implementation(project(":core:lyricsai"))
    implementation(project(":feature:audiostudio"))
    implementation(project(":feature:musicdna"))

    implementation(platform(libs.compose.bom))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.kotlinx.coroutines.android)
}
