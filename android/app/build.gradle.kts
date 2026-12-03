plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val appVersion = file("../../VERSION").readText().trim()
val appCode = file("../../VERSION_CODE").readText().trim().toInt()

android {
    namespace = "com.ssxldev.gitpusher"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.ssxldev.gitpusher"
        minSdk = 26
        targetSdk = 35
        versionCode = appCode
        versionName = appVersion
    }

    signingConfigs {
        create("fixed") {
            storeFile = file("../keystore/gitpusher.jks")
            storePassword = "gitpusher123"
            keyAlias = "gitpusher"
            keyPassword = "gitpusher123"
        }
    }

    buildTypes {
        getByName("debug") {
            signingConfig = signingConfigs.getByName("fixed")
        }
    }

    sourceSets {
        getByName("main").assets.srcDir("../../web")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation("androidx.activity:activity-ktx:1.9.3")
    implementation("androidx.webkit:webkit:1.12.1")
    implementation("androidx.core:core-ktx:1.13.1")
}
