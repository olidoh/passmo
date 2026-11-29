plugins {
    id("com.android.application")
}

val keystoreFile = System.getenv("PASSMO_KEYSTORE_FILE")

android {
    // namespace bleibt das alte Java-Paket. de.modapp.pass ist in Google Play belegt, daher die neue App-ID.
    namespace = "modapp.de.pass"
    compileSdk = 36

    defaultConfig {
        applicationId = "de.modapp.passmo"
        minSdk = 23
        targetSdk = 36
        versionCode = 19
        versionName = "5.0.3"
    }

    signingConfigs {
        if (keystoreFile != null) {
            create("release") {
                storeFile = file(keystoreFile)
                storePassword = System.getenv("PASSMO_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("PASSMO_KEY_ALIAS")
                keyPassword = System.getenv("PASSMO_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        debug {
            // Testversion laeuft neben der installierten App und ersetzt sie nicht.
            applicationIdSuffix = ".test"
            resValue("string", "app_name", "PassMo Test")
        }
        release {
            isMinifyEnabled = false
            if (keystoreFile != null) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    sourceSets {
        getByName("main") {
            java.srcDir("../../core/src/main/java")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    // Haelt die von AndroidX mitgebrachten Kotlin-Bibliotheken auf einer Version.
    implementation(platform("org.jetbrains.kotlin:kotlin-bom:1.8.22"))
    implementation("androidx.appcompat:appcompat:1.7.1")
    implementation("androidx.core:core:1.16.0")
    implementation("com.google.android.material:material:1.12.0")
}
