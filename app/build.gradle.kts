plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

// Release signing comes from environment variables set by the release workflow
// (KEYSTORE_FILE is decoded from the KEYSTORE_BASE64 secret).
val keystoreFile: String? = System.getenv("KEYSTORE_FILE")

android {
    namespace = "io.github.daivietpda.cube3store"
    compileSdk = 35

    defaultConfig {
        applicationId = "io.github.daivietpda.cube3store"
        minSdk = 28
        targetSdk = 35
        versionCode = (project.findProperty("versionCode") as String?)?.toInt() ?: 1
        versionName = (project.findProperty("versionName") as String?) ?: "0.1.2"

        buildConfigField(
            "String", "LATEST_RELEASE_API",
            "\"https://api.github.com/repos/daivietpda/Cube3-ModuleStore/releases/latest\""
        )
    }

    // One store per device: its own app, catalog and words, from the same code. A device can have
    // several names, one for each firmware.
    flavorDimensions += "device"
    productFlavors {
        fun com.android.build.api.dsl.ApplicationProductFlavor.store(
            devices: List<String>, catalog: String, apk: String, minMagisk: Int = 30000
        ) {
            dimension = "device"
            buildConfigField("String[]", "DEVICES", devices.joinToString(", ", "{", "}") { "\"$it\"" })
            buildConfigField("String", "APK_NAME", "\"$apk\"")
            buildConfigField("int", "MIN_MAGISK", "$minMagisk")
            buildConfigField(
                "String", "CATALOG_URL",
                "\"https://raw.githubusercontent.com/daivietpda/Cube3-ModuleStore/main/catalog/$catalog\""
            )
        }
        create("cube3") {
            store(listOf("gazelle"), "index.json", "Cube3ModuleStore.apk")
        }
        create("sei500vt") {
            applicationId = "io.github.daivietpda.sei500vtstore"
            // With the Android 10 of its sister SEI500C the box calls itself tai.
            store(listOf("SEI500VT", "tai"), "sei500vt.json", "SEI500VTModuleStore.apk")
        }
        create("dv8535") {
            applicationId = "io.github.daivietpda.dv8535store"
            // The ViettelTV 4K BOX. Its ROM has Magisk 27007, and all that the store asks of Magisk is there.
            store(listOf("VTTV-SD4K-20"), "dv8535.json", "DV8535ModuleStore.apk", minMagisk = 27000)
        }
    }

    signingConfigs {
        if (keystoreFile != null) {
            create("release") {
                storeFile = file(keystoreFile)
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KEY_ALIAS")
                keyPassword = System.getenv("KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        debug {
            versionNameSuffix = "-debug"
        }
        release {
            isMinifyEnabled = false
            if (keystoreFile != null) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.tv:tv-material:1.0.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.github.topjohnwu.libsu:core:6.0.0")

    testImplementation("junit:junit:4.13.2")
    testImplementation("com.squareup.okhttp3:mockwebserver:4.12.0")
}
