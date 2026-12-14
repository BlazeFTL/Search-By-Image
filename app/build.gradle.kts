plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}
val appVersion = rootProject.file("version.txt").readText().trim()
val shrink = providers.gradleProperty("shrink").orNull != "false"

android {
    namespace = "com.blazeftl.searchbyimage"
    compileSdk { version = release(37) { minorApiLevel = 1 } }
    defaultConfig {
        applicationId = "com.blazeftl.searchbyimage"
        minSdk = 28
        targetSdk = 37
        versionCode = appVersion.replace(".", "").toInt()
        versionName = appVersion
    }
    // Committed on purpose: every build uses the same signature without repository secrets.
    signingConfigs {
        create("shared") {
            storeFile = file("release.p12")
            storeType = "pkcs12"
            storePassword = "searchbyimage"
            keyAlias = "searchbyimage"
            keyPassword = "searchbyimage"
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = shrink
            isShrinkResources = shrink
            isCrunchPngs = shrink
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.getByName("shared")
        }
    }
    if (shrink) {
        androidResources { localeFilters += "en" }
        dependenciesInfo {
            includeInApk = false
            includeInBundle = false
        }
        packaging {
            dex { useLegacyPackaging = true }
            jniLibs { useLegacyPackaging = true }
            resources { excludes += listOf("META-INF/*.version", "kotlin/**", "DebugProbesKt.bin") }
        }
    }
    buildFeatures { compose = true }
}
dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.11.01"))
    implementation("androidx.compose.material3:material3:1.5.0")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.webkit:webkit:1.15.0")
}
