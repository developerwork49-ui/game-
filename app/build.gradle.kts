import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// ---------------------------------------------------------------------------
// Release configuration
// ---------------------------------------------------------------------------
// Signing secrets live in <project>/keystore.properties (git-ignored).
// See docs/RELEASE.md. Without that file, release builds are left unsigned
// (fine for CI / verification, but Play Console needs a signed bundle).
val keystoreProps = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

// AdMob IDs. Defaults are this app's REAL AdMob ids (they are not secrets:
// both ship inside every APK). Override with -P or ~/.gradle/gradle.properties
// (see docs/ADS.md), e.g. pass Google's test ids below for safe development.
// Never click your own live ads: register your phone with
// oddoneout.admobTestDeviceIds instead.
val googleTestAppId = "ca-app-pub-3940256099942544~3347511713"
val googleTestBannerId = "ca-app-pub-3940256099942544/9214589741"
val realAppId = "ca-app-pub-2325535177960715~8053811760"
val realBannerId = "ca-app-pub-2325535177960715/6389376307"
fun prop(name: String, default: String): String =
    (project.findProperty(name) as String?)?.takeIf { it.isNotBlank() } ?: default

val admobAppId = prop("oddoneout.admobAppId", realAppId)
val admobBannerId = prop("oddoneout.admobBannerId", realBannerId)
// Comma-separated hashed device ids (Logcat prints yours on first ad request:
// "Use RequestConfiguration.Builder().setTestDeviceIds(...)"). Those devices
// get live ads marked "Test Ad", so you can't accidentally earn invalid clicks.
val admobTestDeviceIds = prop("oddoneout.admobTestDeviceIds", "")
val adsEnabled = prop("oddoneout.adsEnabled", "true").toBoolean()
// Optional: URL of a remote content manifest for over-the-air level packs.
// Empty = disabled (all content ships inside the app). See docs/CONTENT_GUIDE.md.
val contentManifestUrl = prop("oddoneout.contentManifestUrl", "")

android {
    namespace = "com.oddoneout.brainpuzzle"
    // Compose 1.13 requires compiling against Android API 37.1+.
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        // NOTE: the applicationId is permanent once published on Google Play.
        applicationId = "com.oddoneout.brainpuzzle"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"

        buildConfigField("boolean", "ADS_ENABLED", adsEnabled.toString())
        buildConfigField("String", "ADMOB_BANNER_ID", "\"$admobBannerId\"")
        buildConfigField("String", "ADMOB_TEST_DEVICE_IDS", "\"$admobTestDeviceIds\"")
        buildConfigField("String", "CONTENT_MANIFEST_URL", "\"$contentManifestUrl\"")
        manifestPlaceholders["admobAppId"] = admobAppId
    }

    signingConfigs {
        create("release") {
            if (keystoreProps.isNotEmpty()) {
                storeFile = rootProject.file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            if (keystoreProps.isNotEmpty()) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all { test ->
                test.maxHeapSize = "1g"
                test.systemProperty("robolectric.logging", "stdout")
                // Robolectric's native runtime has no Linux/ARM64 build; fall back
                // to its pure-Java modes there (x86_64 and macOS keep the defaults).
                val os = System.getProperty("os.name").lowercase()
                val arch = System.getProperty("os.arch").lowercase()
                if (os.contains("linux") && (arch == "aarch64" || arch == "arm64")) {
                    test.systemProperty("robolectric.graphicsMode", "LEGACY")
                    test.systemProperty("robolectric.sqliteMode", "LEGACY")
                    test.systemProperty("robolectric.conscryptMode", "OFF")
                }
            }
        }
    }

    packaging {
        resources.excludes += setOf("/META-INF/{AL2.0,LGPL2.1}", "DebugProbesKt.bin")
    }
}

// Loud warning (not an error) if a release is built with Google's test ad ids.
tasks.matching { it.name == "bundleRelease" || it.name == "assembleRelease" }.configureEach {
    doFirst {
        if (adsEnabled && (admobAppId == googleTestAppId || admobBannerId == googleTestBannerId)) {
            logger.warn(
                "WARNING: building a release with Google TEST AdMob ids. " +
                    "Set oddoneout.admobAppId / oddoneout.admobBannerId before uploading to Play."
            )
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.core.splashscreen)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.play.services.ads)
    implementation(libs.ump)

    debugImplementation(libs.compose.ui.tooling)
    debugImplementation(libs.compose.ui.test.manifest)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
}
