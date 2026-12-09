import java.security.KeyStore
import java.security.MessageDigest

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

// One-off ABI selection used by scripts/build-apk.sh; unset keeps both shipping ABIs.
val abiOverride = providers.gradleProperty("jadwal.abi").orNull
    ?.split(',')
    ?.map(String::trim)
    ?.filter(String::isNotEmpty)
    .orEmpty()

android {
    namespace = "com.example.jadwal"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.example.jadwal"
        minSdk = 24
        targetSdk = 36
        versionCode = 69
        versionName = "3.0.1"
    }

    // One versionCode, two APKs: the self-update picks by device ABI (plan §8.5).
    splits {
        abi {
            isEnable = true
            reset()
            include(*(abiOverride.ifEmpty { listOf("arm64-v8a", "armeabi-v7a") }.toTypedArray()))
            isUniversalApk = false
        }
    }

    buildTypes {
        release {
            // D2: keep the debug key this cycle — assetlinks.json and self-update pin it.
            signingConfig = signingConfigs.getByName("debug")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        isCoreLibraryDesugaringEnabled = true
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

kotlin {
    jvmToolchain(17)
}

// Resolved at configuration time so the check is configuration-cache compatible.
val releaseSigning = android.buildTypes.getByName("release").signingConfig
    ?: error("release build type has no signingConfig")
val releaseKeystore = releaseSigning.storeFile
    ?: File(System.getProperty("user.home"), ".android/debug.keystore")
val releaseStorePassword = releaseSigning.storePassword ?: "android"
val releaseKeyAlias = releaseSigning.keyAlias ?: "androiddebugkey"

tasks.register("verifyReleaseSigning") {
    group = "verification"
    description = "Fails unless the release certificate matches the assetlinks.json SHA-256 (D2)."

    val keystore = releaseKeystore
    val storePassword = releaseStorePassword
    val keyAlias = releaseKeyAlias
    val pinned = "028c293e945e861c0425c07febb95c1defb09428661a15acb642a0ecf371f923"

    doLast {
        if (!keystore.isFile) {
            throw GradleException("Release signing keystore not found: $keystore")
        }
        val certificate = KeyStore.getInstance(keystore, storePassword.toCharArray())
            .getCertificate(keyAlias)
            ?: throw GradleException("No certificate '$keyAlias' in $keystore")
        val sha256 = MessageDigest.getInstance("SHA-256")
            .digest(certificate.encoded)
            .joinToString("") { "%02x".format(it) }
        if (sha256 != pinned) {
            throw GradleException(
                "Release certificate SHA-256 $sha256 does not match pinned assetlinks.json " +
                    "value $pinned; App Links and in-place updates would break (D2).",
            )
        }
        logger.lifecycle("Release certificate SHA-256 matches assetlinks.json: $sha256")
    }
}

tasks.matching { it.name == "assembleRelease" }.configureEach {
    dependsOn("verifyReleaseSigning")
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)

    coreLibraryDesugaring(libs.desugar.jdk.libs)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.org.json)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
