plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.devicespoof.module"
    compileSdk = 36

    defaultConfig {
        applicationId = "io.github.yarbtu.devicespoof"
        minSdk = 29
        targetSdk = 35
        versionCode = 43
        versionName = "2.1.0"
    }


    val ksPath = System.getenv("KEYSTORE_FILE").orEmpty()
    signingConfigs {
        if (ksPath.isNotEmpty() && file(ksPath).exists()) {
            create("release") {
                storeFile = file(ksPath)
                storePassword = System.getenv("KEYSTORE_PASS")
                keyAlias = System.getenv("KEY_ALIAS")
                keyPassword = System.getenv("KEY_PASS")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfigs.findByName("release")?.let { signingConfig = it }
        }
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

    compileOnly("io.github.libxposed:api:101.0.1")

    implementation("io.github.libxposed:service:101.0.0") {

        exclude(group = "org.jetbrains.kotlin")
    }
}
