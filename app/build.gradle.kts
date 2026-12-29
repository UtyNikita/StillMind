plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("com.google.devtools.ksp")
}

fun gradleOrEnv(propertyName: String, envName: String): String {
    val fromProperty = (findProperty(propertyName) as String?)?.trim().orEmpty()
    if (fromProperty.isNotEmpty()) return fromProperty
    return System.getenv(envName)?.trim().orEmpty()
}

fun buildConfigString(value: String): String =
    "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\""

val stillmindProxyUrl = gradleOrEnv("stillmindProxyUrl", "STILLMIND_PROXY_URL")
    .ifBlank { gradleOrEnv("STILLMIND_PROXY_URL", "STILLMIND_PROXY_URL") }
val stillmindAppClientId = gradleOrEnv("stillmindAppClientId", "STILLMIND_APP_CLIENT_ID")
    .ifBlank { gradleOrEnv("STILLMIND_APP_CLIENT_ID", "STILLMIND_APP_CLIENT_ID") }

val buildNumber: Int = run {
    val raw = (findProperty("buildNumber") as String?)
        ?.trim()
        ?.takeIf { it.isNotEmpty() }
        ?: System.getenv("BUILD_NUMBER")?.trim()?.takeIf { it.isNotEmpty() }
        ?: "1"
    raw.toIntOrNull()?.takeIf { it > 0 }
        ?: error("buildNumber must be a positive integer, got '$raw'")
}

fun signingEnv(name: String): String? =
    System.getenv(name)?.trim()?.takeIf { it.isNotEmpty() }

val signingKeystorePath = signingEnv("SIGNING_KEYSTORE_PATH")
val signingKeystorePassword = signingEnv("SIGNING_KEYSTORE_PASSWORD")
val signingKeyAlias = signingEnv("SIGNING_KEY_ALIAS")
val signingKeyPassword = signingEnv("SIGNING_KEY_PASSWORD")
val signingValues = listOf(
    signingKeystorePath,
    signingKeystorePassword,
    signingKeyAlias,
    signingKeyPassword,
)
val hasReleaseSigning = signingValues.all { it != null }
if (signingValues.any { it != null } && !hasReleaseSigning) {
    error(
        "Release signing requires SIGNING_KEYSTORE_PATH, SIGNING_KEYSTORE_PASSWORD, " +
            "SIGNING_KEY_ALIAS, and SIGNING_KEY_PASSWORD",
    )
}
if (hasReleaseSigning && !file(signingKeystorePath!!).isFile) {
    error("SIGNING_KEYSTORE_PATH does not point to a keystore file: $signingKeystorePath")
}

android {
    namespace = "com.stillmind.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.stillmind.app"
        minSdk = 26
        targetSdk = 35
        versionCode = buildNumber
        versionName = "1.0.$buildNumber"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        resourceConfigurations += listOf("en", "ru", "de")
        buildConfigField("String", "STILLMIND_PROXY_URL", buildConfigString(stillmindProxyUrl))
        buildConfigField("String", "STILLMIND_APP_CLIENT_ID", buildConfigString(stillmindAppClientId))
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = file(signingKeystorePath!!)
                storePassword = signingKeystorePassword
                keyAlias = signingKeyAlias
                keyPassword = signingKeyPassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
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
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.8.7")
    implementation("androidx.navigation:navigation-compose:2.8.5")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    debugImplementation("androidx.compose.ui:ui-tooling")

    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")

    implementation("androidx.datastore:datastore-preferences:1.1.1")
    implementation("androidx.security:security-crypto:1.0.0")
    implementation("androidx.work:work-runtime-ktx:2.10.0")

    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.9.0")
}
