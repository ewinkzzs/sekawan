import java.security.MessageDigest
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.exists()) {
        keystorePropertiesFile.inputStream().use(::load)
    }
}

val spacePropertiesFile = rootProject.file("space.properties")
val spaceProperties = Properties().apply {
    if (spacePropertiesFile.exists()) {
        spacePropertiesFile.inputStream().use(::load)
    }
}

val rawSpaceUrl = spaceProperties.getProperty("space.url", "").trim()
val rawSpaceClientKey = spaceProperties.getProperty("space.clientKey", "").trim()
val spaceMask = MessageDigest.getInstance("SHA-256")
    .digest("$rawSpaceUrl|$rawSpaceClientKey|muse-space-vault-v1".toByteArray(Charsets.UTF_8))
fun encodeSecretHex(plain: String, mask: ByteArray): String {
    if (plain.isEmpty()) return ""
    val bytes = plain.toByteArray(Charsets.UTF_8)
    val sb = StringBuilder(bytes.size * 2)
    for (i in bytes.indices) {
        val salt = ((i * 31 + 17) and 0xFF)
        val enc = ((bytes[i].toInt() and 0xFF) xor (mask[i % mask.size].toInt() and 0xFF) xor salt) and 0xFF
        sb.append(String.format("%02x", enc))
    }
    return sb.toString()
}

val spaceMaskHex = spaceMask.joinToString("") { String.format("%02x", it.toInt() and 0xFF) }
val spaceEndpointHex = encodeSecretHex(rawSpaceUrl, spaceMask)
val spaceClientKeyHex = encodeSecretHex(rawSpaceClientKey, spaceMask)

android {
    namespace = "com.museai.container"
    compileSdk = 34

    defaultConfig {
        // Keep this id and the signing key: Android only updates in place, with logins kept, when both match.
        applicationId = "com.musemulti.next"
        minSdk = 26
        targetSdk = 34
        versionCode = 230
        versionName = "2.3.0"

        // "owner/repo" whose GitHub releases feed the in-app updater. Empty hides the updater.
        buildConfigField("String", "UPDATE_REPO", "\"${project.findProperty("updateRepo") ?: ""}\"")
        buildConfigField("String", "SPACE_MASK_HEX", "\"$spaceMaskHex\"")
        buildConfigField("String", "SPACE_EP_HEX", "\"$spaceEndpointHex\"")
        buildConfigField("String", "SPACE_CK_HEX", "\"$spaceClientKeyHex\"")
    }

    signingConfigs {
        if (keystorePropertiesFile.exists()) {
            create("release") {
                storeFile = rootProject.file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
                enableV1Signing = true
                enableV2Signing = true
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            if (keystorePropertiesFile.exists()) {
                signingConfig = signingConfigs.getByName("release")
            } else {
                // Installable for testing; use keystore.properties for anything you distribute.
                signingConfig = signingConfigs.getByName("debug")
            }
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

    testOptions {
        unitTests.isIncludeAndroidResources = true
        unitTests.all {
            it.maxParallelForks = 1
            it.maxHeapSize = "768m"
            it.systemProperty("roborazzi.test.record", "true")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.webkit:webkit:1.12.1")

    implementation(platform("androidx.compose:compose-bom:2024.10.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.13")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.32.2")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.32.2")
    testImplementation(platform("androidx.compose:compose-bom:2024.10.01"))
    testImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
