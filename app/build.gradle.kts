plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.trueng.xashamxx"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.trueng.xashamxx"
        minSdk = 26
        targetSdk = 35
        versionCode = 2
        versionName = "0.2.0-prototype"
    }

    // Two independently installable APKs. Native engine integration is NOT complete.
    flavorDimensions += "client"
    productFlavors {
        create("fwgs") {
            dimension = "client"
            applicationId = "com.trueng.xashfwgs"
            resValue("string", "app_name", "Trueng Xash3D FWGS")
            resValue("string", "client_variant", "XASH3D FWGS")
        }
        create("cs16client") {
            dimension = "client"
            applicationId = "com.trueng.cs16client"
            resValue("string", "app_name", "Trueng CS16Client")
            resValue("string", "client_variant", "CS16CLIENT")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.documentfile:documentfile:1.0.1")
}
