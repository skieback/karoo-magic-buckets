plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.serialization")
}

// Xert's native engine is a private, licensed download (Xert > Integrations > Partner Apps).
// It is never committed here: put it in xert-engine/ (git-ignored) or let CI fetch it from the
// private repo. Without it the app builds with the stand-in engine.
val xertEngineDir = rootProject.file("xert-engine")
val hasXertEngine = file("${xertEngineDir}/android/arm64-v8a/libxertengine.a").exists()

android {
    namespace = "dev.magicbuckets.karoo"
    compileSdk = 35

    defaultConfig {
        applicationId = "dev.magicbuckets.karoo"
        minSdk = 26
        targetSdk = 34
        versionCode = 3
        versionName = "0.3.0"

        // Xert OAuth client id of the approved "Magic Buckets for Karoo" partner app.
        // Public client (PKCE, no secret), so it is fine in source. Override with -PXERT_CLIENT_ID=... or env
        // (e.g. a personal "My App" xa_ id for testing).
        val xertClientId = (project.findProperty("XERT_CLIENT_ID") as String?)
            ?: System.getenv("XERT_CLIENT_ID")?.takeIf { it.isNotBlank() }
            ?: "magic_buckets_for_karoo_lpswpl"
        buildConfigField("String", "XERT_CLIENT_ID", "\"$xertClientId\"")
        buildConfigField("boolean", "XERT_NATIVE", hasXertEngine.toString())

        if (hasXertEngine) {
            ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
            externalNativeBuild {
                cmake {
                    arguments += listOf("-DXERT_ENGINE_DIR=${xertEngineDir.absolutePath}", "-DANDROID_STL=c++_static")
                }
            }
        }
    }

    if (hasXertEngine) {
        externalNativeBuild {
            cmake {
                path = file("src/main/cpp/CMakeLists.txt")
                version = "3.22.1"
            }
        }
        ndkVersion = "27.0.12077973"
    }

    buildTypes {
        release {
            // Sideloaded personal build: sign with the debug key so it installs without extra setup.
            signingConfig = signingConfigs.getByName("debug")
            isMinifyEnabled = false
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
        buildConfig = true
    }
}

dependencies {
    implementation("io.hammerhead:karoo-ext:1.1.10")

    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.6.3")
    implementation("com.jakewharton.timber:timber:5.0.1")

    testImplementation("junit:junit:4.13.2")
}
