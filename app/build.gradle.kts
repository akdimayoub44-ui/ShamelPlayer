plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}
android {
    namespace = "com.shamel.player"
    compileSdk = 34
    defaultConfig { applicationId = "com.shamel.player"; minSdk = 24; targetSdk = 34; versionCode = 1; versionName = "1.0" }
    // One fixed key for every build, so updates install over the old app and the device ID stays the same.
    signingConfigs {
        create("shamel") {
            storeFile = file("shamel.jks"); storePassword = "shamel2026"
            keyAlias = "shamel"; keyPassword = "shamel2026"
        }
    }
    buildTypes { getByName("debug") { signingConfig = signingConfigs.getByName("shamel") } }
    buildFeatures { compose = true }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.09.00"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.media3:media3-exoplayer:1.4.1")
    implementation("androidx.media3:media3-exoplayer-hls:1.4.1")
    implementation("androidx.media3:media3-exoplayer-dash:1.4.1")
    implementation("androidx.media3:media3-exoplayer-rtsp:1.4.1")
    implementation("androidx.media3:media3-ui:1.4.1")
    implementation("io.coil-kt:coil-compose:2.7.0")
}
