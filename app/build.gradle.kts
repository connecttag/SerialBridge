plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.bridge.serial"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.bridge.serial"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    flavorDimensions += "vpn"
    productFlavors {
        create("direct") {
            dimension = "vpn"
            applicationIdSuffix = ".direct"
            versionNameSuffix = "-direct"
        }
        create("wireguard") {
            dimension = "vpn"
            applicationIdSuffix = ".wg"
            versionNameSuffix = "-wireguard"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("debug")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    buildFeatures {
        compose = true
    }

    testOptions {
        unitTests {
            isReturnDefaultValues = true
        }
    }
}

dependencies {
    implementation("org.connecttag.serial:serial-core:0.1.0")
    implementation(libs.usb.serial.android)

    // WireGuard SDK is included ONLY in the 'wireguard' flavor
    add("wireguardImplementation", "org.connecttag.wireguard:wireguard-core:0.1.0")
    add("wireguardImplementation", "org.connecttag.wireguard:wireguard-config:0.1.0")
    add("wireguardImplementation", "org.connecttag.wireguard:wireguard-runtime:0.1.0")
    add("wireguardImplementation", "org.connecttag.wireguard:wireguard-android:0.1.0")
    add("wireguardImplementation", "org.connecttag.wireguard:wireguard-storage:0.1.0")

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons)

    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.core)
    testImplementation(libs.kotlinx.coroutines.test)

    debugImplementation(libs.androidx.compose.ui.tooling)
}
