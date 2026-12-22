import java.util.Base64
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

val keystoreProps = Properties().apply {
    val propsFile = rootProject.file("keystore.properties")
    if (propsFile.exists()) {
        propsFile.inputStream().use { load(it) }
    }
}

fun resolveSigningValue(propKey: String, vararg envKeys: String): String? =
    keystoreProps.getProperty(propKey)?.trim()?.takeIf { it.isNotEmpty() }
        ?: envKeys.firstNotNullOfOrNull { System.getenv(it)?.trim()?.takeIf { v -> v.isNotEmpty() } }

fun resolveKeystoreFile(rawPath: String?, base64Keystore: String?): File? {
    val path = rawPath?.takeIf { it.isNotBlank() }
    if (path != null) {
        val expanded = if (path.startsWith("~/")) {
            System.getProperty("user.home") + path.substring(1)
        } else {
            path
        }
        return file(expanded)
    }
    val encoded = base64Keystore?.replace("\\s+".toRegex(), "")?.takeIf { it.isNotEmpty() } ?: return null
    val decodedFile = File(System.getProperty("java.io.tmpdir"), "omux-release-keystore.jks")
    decodedFile.parentFile.mkdirs()
    decodedFile.writeBytes(Base64.getDecoder().decode(encoded))
    return decodedFile
}

val releaseStoreFile = resolveKeystoreFile(
    resolveSigningValue("storeFile", "STORE_FILE", "OMUX_STORE_FILE"),
    System.getenv("KEYSTORE_BASE64")
)
val releaseStorePassword = resolveSigningValue("storePassword", "STORE_PASSWORD", "OMUX_STORE_PASSWORD")
val releaseKeyAlias = resolveSigningValue("keyAlias", "KEY_ALIAS", "OMUX_KEY_ALIAS")
val releaseKeyPassword = resolveSigningValue("keyPassword", "KEY_PASSWORD", "OMUX_KEY_PASSWORD")
val hasReleaseSigning = releaseStoreFile != null &&
    releaseStoreFile.exists() &&
    !releaseStorePassword.isNullOrEmpty() &&
    !releaseKeyAlias.isNullOrEmpty() &&
    !releaseKeyPassword.isNullOrEmpty()

android {
    namespace = "com.omux.launcher"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.omux.launcher"
        minSdk = 26
        targetSdk = 35
        versionCode = 10
        versionName = "1.0.10"

        vectorDrawables {
            useSupportLibrary = true
        }
    }

    signingConfigs {
        create("release") {
            if (hasReleaseSigning) {
                storeFile = releaseStoreFile
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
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

    buildFeatures {
        compose = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.8.7")
    implementation("androidx.activity:activity-compose:1.9.3")

    implementation(platform("androidx.compose:compose-bom:2024.11.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")

    debugImplementation("androidx.compose.ui:ui-tooling")
}
