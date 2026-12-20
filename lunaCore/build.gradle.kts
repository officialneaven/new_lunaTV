plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Compile the actual Luna sources for mobile, without the TV entry point or D-pad screens.
android {
    namespace = "com.luna.browser"
    compileSdk = 36
    defaultConfig { minSdk = 26 }
    buildFeatures { compose = true }
    sourceSets["main"].apply {
        res.srcDir("../app/src/main/res")
        assets.srcDir("../app/src/main/assets")
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
kotlin {
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
    sourceSets["main"].kotlin.apply {
        srcDirs("../app/src/main/java", "../shared")
        include("dev/**", "com/luna/browser/AppState.kt", "com/luna/browser/browser/**",
            "com/luna/browser/data/**", "com/luna/browser/remote/**",
            "com/luna/browser/ui/components/**", "com/luna/browser/ui/theme/**")
    }
}
dependencies {
    api(platform("androidx.compose:compose-bom:2024.12.01"))
    api("androidx.compose.ui:ui")
    api("androidx.compose.foundation:foundation")
    api("androidx.compose.material3:material3")
    api("androidx.compose.material:material-icons-extended")
    api("androidx.activity:activity-compose:1.9.0")
    api("androidx.core:core-ktx:1.17.0")
    api("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    api("io.coil-kt:coil-compose:2.7.0")
    api("androidx.webkit:webkit:1.11.0")
    api("io.github.webrtc-sdk:android:150.7871.10")
    api("com.google.zxing:core:3.5.3")
}
