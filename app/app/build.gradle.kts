plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.kapt")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("com.google.dagger.hilt.android")
}

if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
}

val debugBaseUrl = "http://10.0.2.2:8080/api/v1/"
val debugWsUrl = "ws://10.0.2.2:8080/ws"
val prodBaseUrl = "https://gng-backend-eegf.onrender.com/api/v1/"
val prodWsUrl = "wss://gng-backend-eegf.onrender.com/ws"

val baseUrlOverride = (project.findProperty("sonus.baseUrl") as String?)?.takeIf { it.isNotBlank() }
val wsUrlOverride = (project.findProperty("sonus.wsUrl") as String?)?.takeIf { it.isNotBlank() }

val appVersionCode = (project.findProperty("sonus.versionCode") as String?)?.toIntOrNull() ?: 1
val appVersionName = (project.findProperty("sonus.versionName") as String?)?.takeIf {
    it.isNotBlank()
} ?: "1.0"

val releaseKeystorePath = (System.getenv("Sonus_KEYSTORE_FILE")
    ?: project.findProperty("sonus.keystoreFile") as String?)?.takeIf { it.isNotBlank() }
val releaseKeystorePassword = (System.getenv("Sonus_KEYSTORE_PASSWORD")
    ?: project.findProperty("sonus.keystorePassword") as String?)?.takeIf { it.isNotBlank() }
val releaseKeyAlias = (System.getenv("Sonus_KEY_ALIAS")
    ?: project.findProperty("sonus.keyAlias") as String?)?.takeIf { it.isNotBlank() }
val releaseKeyPassword = (System.getenv("Sonus_KEY_PASSWORD")
    ?: project.findProperty("sonus.keyPassword") as String?)?.takeIf { it.isNotBlank() }

android {
    namespace = "sonus.android"
    compileSdk = 34

    defaultConfig {
        applicationId = "sonus.android"
        minSdk = 26
        targetSdk = 34
        versionCode = appVersionCode
        versionName = appVersionName

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }

        buildConfigField("String", "BASE_URL", "\"${baseUrlOverride ?: debugBaseUrl}\"")
        buildConfigField("String", "WS_URL", "\"${wsUrlOverride ?: debugWsUrl}\"")
        manifestPlaceholders["usesCleartextTraffic"] = "true"
    }

    signingConfigs {
        if (releaseKeystorePath != null &&
            releaseKeystorePassword != null &&
            releaseKeyAlias != null
        ) {
            create("release") {
                storeFile = file(releaseKeystorePath)
                storePassword = releaseKeystorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword ?: releaseKeystorePassword
            }
        }
    }

    buildTypes {
        debug {
            if (baseUrlOverride == null) {
                buildConfigField("String", "BASE_URL", "\"$debugBaseUrl\"")
            }
            if (wsUrlOverride == null) {
                buildConfigField("String", "WS_URL", "\"$debugWsUrl\"")
            }
        }
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("release")
            buildConfigField("String", "BASE_URL", "\"${baseUrlOverride ?: prodBaseUrl}\"")
            buildConfigField("String", "WS_URL", "\"${wsUrlOverride ?: prodWsUrl}\"")
            manifestPlaceholders["usesCleartextTraffic"] = "false"
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    kotlinOptions {
        jvmTarget = "11"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.1"
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

kapt {
    correctErrorTypes = true
}

dependencies {
    implementation("androidx.core:core-ktx:1.12.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.6.2")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.6.2")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.6.2")
    implementation("androidx.activity:activity-compose:1.8.2")

    implementation(platform("androidx.compose:compose-bom:2023.08.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.navigation:navigation-compose:2.7.3")

    implementation("com.google.dagger:hilt-android:2.48.1")
    kapt("com.google.dagger:hilt-compiler:2.48.1")
    implementation("androidx.hilt:hilt-navigation-compose:1.1.0")

    implementation("com.squareup.retrofit2:retrofit:2.9.0")
    implementation("com.jakewharton.retrofit:retrofit2-kotlinx-serialization-converter:1.0.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.squareup.okhttp3:logging-interceptor:4.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.6.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3")

    implementation("androidx.datastore:datastore-preferences:1.0.0")
    implementation("androidx.security:security-crypto:1.1.0-alpha06")
    implementation("io.coil-kt:coil-compose:2.5.0")

    implementation(platform("com.google.firebase:firebase-bom:33.5.1"))
    implementation("com.google.firebase:firebase-messaging")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.7.3")

            implementation("androidx.camera:camera-camera2:1.3.4")
    implementation("androidx.camera:camera-lifecycle:1.3.4")
    implementation("androidx.camera:camera-view:1.3.4")
    implementation("com.google.mlkit:barcode-scanning:17.2.0")
    implementation("com.google.zxing:core:3.5.3")

    testImplementation("junit:junit:4.13.2")
    testImplementation("io.mockk:mockk:1.13.8")
    testImplementation("app.cash.turbine:turbine:1.0.0")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.7.3")

    androidTestImplementation("androidx.test.ext:junit:1.1.5")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.5.1")
    androidTestImplementation(platform("androidx.compose:compose-bom:2023.08.00"))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")

    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
