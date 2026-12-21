plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val signingValues = listOf(
    System.getenv("SIFT_STORE_FILE"),
    System.getenv("SIFT_STORE_PASSWORD"),
    System.getenv("SIFT_KEY_ALIAS"),
    System.getenv("SIFT_KEY_PASSWORD")
)
val releaseSigningConfigured = signingValues.all { !it.isNullOrBlank() }

android {
    namespace = "ir.sift.app"
    compileSdk = 35
    buildToolsVersion = "35.0.0"

    defaultConfig {
        applicationId = "com.sift.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 19
        versionName = "0.3.0-alpha.1"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "SIFT_WEB_URL", "\"https://web.siftapp.ir/\"")
        buildConfigField("String", "SIFT_SHELL_VERSION", "\"1.0.0\"")
    }

    signingConfigs {
        create("release") {
            if (releaseSigningConfigured) {
                storeFile = file(signingValues[0]!!)
                storePassword = signingValues[1]
                keyAlias = signingValues[2]
                keyPassword = signingValues[3]
            }
        }
    }

    buildTypes {
        release {
            signingConfig = if (releaseSigningConfigured) {
                signingConfigs.getByName("release")
            } else null
            isMinifyEnabled = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures { buildConfig = true }
}

val validateReleaseSigning = tasks.register("validateReleaseSigning") {
    doLast {
        if (!releaseSigningConfigured) {
            throw GradleException(
                "Release APKs require SIFT_STORE_FILE, SIFT_STORE_PASSWORD, SIFT_KEY_ALIAS, and SIFT_KEY_PASSWORD."
            )
        }
        if (!project.file(signingValues[0]!!).isFile) {
            throw GradleException("The configured SIFT_STORE_FILE does not exist.")
        }
    }
}
tasks.configureEach {
    if (name == "packageRelease" || name == "packageReleaseBundle" ||
        (name.startsWith("package") && name.contains("Release") && name.endsWith("Apk"))
    ) {
        dependsOn(validateReleaseSigning)
    }
}

dependencies {
    implementation("androidx.webkit:webkit:1.18.0")
    testImplementation("junit:junit:4.13.2")
}
