plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.google.gms.google-services")
}

android {
    namespace = "id.eparkir.rayns"
    compileSdk = 36

    defaultConfig {
        applicationId = "id.eparkir.rayns"
        minSdk = 24
        targetSdk = 36
        versionCode = System.getenv("EPARKIR_VERSION_CODE")?.toIntOrNull() ?: 1
        versionName = System.getenv("EPARKIR_VERSION_NAME")?.takeIf { it.isNotBlank() } ?: "1.0.0"

        val appApiKey = System.getenv("EPARKIR_APP_API_KEY").orEmpty().trim()
        val uploadApiKey = System.getenv("EPARKIR_UPLOAD_API_KEY").orEmpty().trim()
        val googleWebClientId = System.getenv("EPARKIR_GOOGLE_WEB_CLIENT_ID").orEmpty().trim()
        buildConfigField("String", "EPARKIR_APP_API_KEY", "\"$appApiKey\"")
        buildConfigField("String", "EPARKIR_UPLOAD_API_KEY", "\"$uploadApiKey\"")
        buildConfigField("String", "EPARKIR_GOOGLE_WEB_CLIENT_ID", "\"$googleWebClientId\"")

        ndk {
            abiFilters += listOf("armeabi-v7a", "arm64-v8a")
        }
    }

    signingConfigs {
        val releaseStorePath = System.getenv("EPARKIR_KEYSTORE_PATH")
        val releaseStoreFile = releaseStorePath?.takeIf { it.isNotBlank() }?.let { rootProject.file(it) }
        val releaseStorePassword = System.getenv("EPARKIR_STORE_PASSWORD")
        val releaseKeyAlias = System.getenv("EPARKIR_KEY_ALIAS")
        val releaseKeyPassword = System.getenv("EPARKIR_KEY_PASSWORD")

        create("release") {
            if (
                releaseStoreFile != null &&
                releaseStoreFile.exists() &&
                !releaseStorePassword.isNullOrBlank() &&
                !releaseKeyAlias.isNullOrBlank() &&
                !releaseKeyPassword.isNullOrBlank()
            ) {
                storeFile = releaseStoreFile
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
            enableV1Signing = true
            enableV2Signing = true
            enableV3Signing = true
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.getByName("release")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            // Biarkan kosong agar memakai signing default debug AGP
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        viewBinding = true
        buildConfig = true
    }
}

dependencies {
    // Core Android & UI
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.constraintlayout:constraintlayout:2.1.4")
    implementation("androidx.recyclerview:recyclerview:1.3.2")
    implementation("androidx.activity:activity-ktx:1.9.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.4")

    // Coroutines untuk AuthMediaApiClient & ViewModel
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")

    // Sign in with Google (AndroidX Credential Manager)
    implementation("androidx.credentials:credentials:1.3.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.3.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")

    // Keamanan Penyimpanan Lokal
    implementation("androidx.security:security-crypto:1.1.0-alpha06")

    // CameraX (Foto kendaraan, preview kamera, & analisis langsung)
    val cameraxVersion = "1.3.4"
    implementation("androidx.camera:camera-core:$cameraxVersion")
    implementation("androidx.camera:camera-camera2:$cameraxVersion")
    implementation("androidx.camera:camera-lifecycle:$cameraxVersion")
    implementation("androidx.camera:camera-view:$cameraxVersion")

    // Barcode Generator / Encoder (ZXing)
    implementation("com.journeyapps:zxing-android-embedded:4.3.0")
    implementation("com.google.zxing:core:3.5.3")

    // ML Kit Barcode Scanning & Text Recognition (OCR Plat Nomor)
    implementation("com.google.mlkit:barcode-scanning:17.2.0")
    implementation("com.google.mlkit:text-recognition:16.0.0")
}
