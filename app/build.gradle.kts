import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.gms.google-services")
}

// Release signing -- keystore.properties and the keystore are never committed.
// Greywire has its own upload key (not Prosaurus's); see RELEASE.md.
val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties()
if (keystorePropertiesFile.exists()) {
    keystoreProperties.load(keystorePropertiesFile.inputStream())
}

// Active environment config -- set by switch-env.ps1, never committed
val envPropertiesFile = rootProject.file("environments/active.properties")
val envProperties = Properties()
if (envPropertiesFile.exists()) {
    envProperties.load(envPropertiesFile.inputStream())
}

android {
    namespace = "com.cherryblossomdev.greywire"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.cherryblossomdev.greywire"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "0.1.0"

        // Backend API version this app was designed to work with (informational).
        buildConfigField("String", "COMPATIBLE_API_VERSION", "\"1.0.0\"")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    signingConfigs {
        if (keystorePropertiesFile.exists()) {
            create("release") {
                storeFile = file(keystoreProperties["storeFile"] as String)
                storePassword = keystoreProperties["storePassword"] as String
                keyAlias = keystoreProperties["keyAlias"] as String
                keyPassword = keystoreProperties["keyPassword"] as String
            }
        }
    }

    buildTypes {
        debug {
            val debugUrl = envProperties.getProperty("BASE_URL", "http://10.0.2.2:3001/")
            buildConfigField("String", "BASE_URL", "\"$debugUrl\"")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfigs.findByName("release")?.let { signingConfig = it }
            buildConfigField("String", "BASE_URL", "\"https://www.prosaurus.com/\"")
        }
        // The release build (minified by R8) against the environment in active.properties,
        // signed with the debug key so it installs anywhere: for checking that R8 hasn't
        // broken anything (Gson models, Retrofit) before a release. Never uploaded.
        // ./gradlew assembleReleaseTest
        create("releaseTest") {
            initWith(getByName("release"))
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += listOf("release")
            val testUrl = envProperties.getProperty("BASE_URL", "http://10.0.2.2:3001/")
            buildConfigField("String", "BASE_URL", "\"$testUrl\"")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.12.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.7.0")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation(platform("androidx.compose:compose-bom:2026.06.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    // Navigation
    implementation("androidx.navigation:navigation-compose:2.7.7")

    // ViewModel
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.7.0")

    // Retrofit + OkHttp for networking
    implementation("com.squareup.retrofit2:retrofit:2.9.0")
    implementation("com.squareup.retrofit2:converter-gson:2.9.0")
    implementation("com.google.code.gson:gson:2.10.1")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.squareup.okhttp3:logging-interceptor:4.12.0")

    // Rich-text editing for bios (HTML in and out, like the web's Tiptap editor)
    implementation("com.mohamedrejeb.richeditor:richeditor-compose:1.2.1")

    // Drag to reorder (a set list's songs), Apache 2.0
    implementation("sh.calvin.reorderable:reorderable:3.1.0")

    // Images (profile photos), same as the Prosaurus app
    implementation("io.coil-kt:coil-compose:2.5.0")

    // Encrypted SharedPreferences for secure token storage
    implementation("androidx.security:security-crypto:1.1.0-alpha06")

    // Session playback: ExoPlayer, streaming through OkHttp to send the token (as ../Android does)
    implementation("androidx.media3:media3-exoplayer:1.2.1")
    implementation("androidx.media3:media3-datasource-okhttp:1.2.1")
    // Chat videos: the player view with its controls
    implementation("androidx.media3:media3-ui:1.2.1")

    // QR scanning for pedal serials: Google's code scanner UI (Play services),
    // no camera permission needed in the app
    implementation("com.google.android.gms:play-services-code-scanner:16.1.0")

    // Push notifications, same versions as ../Android
    implementation(platform("com.google.firebase:firebase-bom:32.7.4"))
    implementation("com.google.firebase:firebase-messaging")

    // Coroutines
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3")

    // Socket.IO for live chat, as in the Prosaurus app (org.json is part of Android)
    implementation("io.socket:socket.io-client:2.1.0") {
        exclude(group = "org.json", module = "json")
    }

    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.6.1")
    androidTestImplementation(platform("androidx.compose:compose-bom:2026.06.01"))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
