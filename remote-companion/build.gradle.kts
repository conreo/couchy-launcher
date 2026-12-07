plugins {
    id("com.android.application")
}

android {
    namespace = "com.conreo.couchytv.remote"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.conreo.couchytv.remote"
        minSdk = 28
        targetSdk = 34
        versionCode = 3
        versionName = "1.0.2"
    }

    val ciKeystore = System.getenv("KEYSTORE_FILE")
    signingConfigs {
        if (ciKeystore != null) {
            create("ci") {
                storeFile = file(ciKeystore)
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KEY_ALIAS")
                keyPassword = System.getenv("KEY_PASSWORD")
            }
        }
    }
    buildTypes {
        release {
            signingConfig = when {
                ciKeystore != null -> signingConfigs.getByName("ci")
                project.hasProperty("localSign") -> signingConfigs.getByName("debug")
                else -> null
            }
        }
    }

    buildFeatures { aidl = true }
    sourceSets.getByName("main").aidl.srcDir(rootProject.file("remote-protocol"))
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }
}
