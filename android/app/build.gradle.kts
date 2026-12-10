plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.example.newscardai"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.example.newscardai"
        minSdk = 29
        targetSdk = 36
        versionCode = 5
        versionName = "1.4.0"
    }
    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2026.12.00")
    implementation(composeBom)
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.11.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    debugImplementation("androidx.compose.ui:ui-tooling")
}


// CI_COMPAT_ANDROIDX_PIN
configurations.configureEach {
    resolutionStrategy.eachDependency {
        when (requested.group) {
            "androidx.compose.animation",
            "androidx.compose.foundation",
            "androidx.compose.runtime",
            "androidx.compose.ui" -> useVersion("1.9.4")
            "androidx.compose.material3" -> useVersion("1.4.0")
            "androidx.compose.material" -> useVersion("1.8.3")
            "androidx.lifecycle" -> useVersion("2.9.4")
            "androidx.activity" -> useVersion("1.10.1")
        }
    }
}
