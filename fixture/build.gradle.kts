plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "dev.tessera.fixture"
    compileSdk = 37

    defaultConfig {
        applicationId = "dev.tessera.fixture"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(libs.core.ktx)
}
