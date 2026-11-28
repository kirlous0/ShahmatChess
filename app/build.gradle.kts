plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

val releaseKeystorePath: String? = System.getenv("SHAHMAT_KEYSTORE_PATH")?.takeIf { it.isNotBlank() }
val releaseKeystorePass: String? = System.getenv("SHAHMAT_KEYSTORE_PASS")?.takeIf { it.isNotBlank() }
val releaseKeyAlias: String? = System.getenv("SHAHMAT_KEY_ALIAS")?.takeIf { it.isNotBlank() }
val releaseKeyPass: String? = System.getenv("SHAHMAT_KEY_PASS")?.takeIf { it.isNotBlank() }
val hasValidReleaseSigningSecrets: Boolean =
    releaseKeystorePath != null &&
        releaseKeystorePass != null &&
        releaseKeyAlias != null &&
        releaseKeyPass != null &&
        file(releaseKeystorePath).exists()

android {
    namespace = "com.shahmat.chess"
    compileSdk = 35
    ndkVersion = "27.2.12479018"

    defaultConfig {
        applicationId = "com.shahmat.chess"
        minSdk = 26
        targetSdk = 35
        versionCode = 2
        versionName = "2.0.0-offline"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        ndk {
            abiFilters += listOf("arm64-v8a", "x86_64")
        }
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    signingConfigs {
        if (hasValidReleaseSigningSecrets) {
            create("release") {
                storeFile = file(releaseKeystorePath!!)
                storePassword = releaseKeystorePass
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPass
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            isMinifyEnabled = false
            isShrinkResources = false
            if (hasValidReleaseSigningSecrets) {
                signingConfig = signingConfigs.getByName("release")
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    androidResources {
        noCompress += listOf("nnue", "gguf", "wav", "rtbw", "rtbz")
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
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
        jniLibs {
            useLegacyPackaging = false
        }
    }
}

// Fail safely if a signed release build is explicitly requested without secure environment secrets
gradle.taskGraph.whenReady {
    val wantsReleasePackage = allTasks.any {
        it.path == ":app:packageRelease" || it.path == ":app:bundleRelease"
    }
    if (wantsReleasePackage && !hasValidReleaseSigningSecrets) {
        throw GradleException(
            "Refusing to package unsigned/insecure Release build: set SHAHMAT_KEYSTORE_PATH, " +
                "SHAHMAT_KEYSTORE_PASS, SHAHMAT_KEY_ALIAS, and SHAHMAT_KEY_PASS environment variables."
        )
    }
}

dependencies {
    implementation(project(":chess-core"))
    implementation(project(":chess-engine"))
    implementation(project(":chess-coach"))
    implementation(project(":local-ai"))
    implementation(project(":move-classification"))
    implementation(project(":puzzle-system"))
    implementation(project(":opening-explorer"))
    implementation(project(":analysis-system"))
    implementation(project(":training-system"))
    implementation(project(":database"))
    implementation(project(":themes"))
    implementation(project(":sound-system"))
    implementation(project(":ui-components"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    debugImplementation(libs.androidx.ui.tooling)
}
