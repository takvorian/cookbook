import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

// Every CI build gets a higher version code so the phone accepts it as an update.
val buildNumber = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()

val STORE_FILE = "storeFile"
val STORE_PASSWORD = "storePassword"
val KEY_ALIAS = "keyAlias"
val KEY_PASSWORD = "keyPassword"

/** Signing values from COOKBOOK_KEYSTORE_* environment variables (CI) or keystore.properties (local). */
fun signingSettings(): Map<String, String>? {
    val fromEnvironment = mapOf(
        STORE_FILE to System.getenv("COOKBOOK_KEYSTORE_FILE"),
        STORE_PASSWORD to System.getenv("COOKBOOK_KEYSTORE_PASSWORD"),
        KEY_ALIAS to System.getenv("COOKBOOK_KEY_ALIAS"),
        KEY_PASSWORD to System.getenv("COOKBOOK_KEYSTORE_PASSWORD"))
    val complete = fromEnvironment.filterValues { !it.isNullOrBlank() }.mapValues { it.value!! }
    if (complete.size == fromEnvironment.size) {
        return complete
    }
    val file = rootProject.file("keystore.properties")
    if (!file.exists()) {
        return null
    }
    val properties = Properties().apply { file.inputStream().use { load(it) } }
    return listOf(STORE_FILE, STORE_PASSWORD, KEY_ALIAS, KEY_PASSWORD)
        .associateWith { properties.getProperty(it) ?: error("$it is missing in keystore.properties") }
}

android {
    namespace = "de.tiktak.cookbook"
    compileSdk = 36

    defaultConfig {
        applicationId = "de.tiktak.cookbook"
        minSdk = 26
        targetSdk = 35
        versionCode = buildNumber
        versionName = "1.0.$buildNumber"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // One fixed key, so every new build installs over the previous one without losing settings.
    // The repository is public, so the keystore is never committed: locally it is configured in
    // android/keystore.properties (git-ignored), in CI through COOKBOOK_KEYSTORE_* secrets.
    // Without either, release builds stay unsigned.
    val releaseSigning = signingSettings()
    signingConfigs {
        if (releaseSigning != null) {
            create("release") {
                storeFile = rootProject.file(releaseSigning.getValue(STORE_FILE))
                storePassword = releaseSigning.getValue(STORE_PASSWORD)
                keyAlias = releaseSigning.getValue(KEY_ALIAS)
                keyPassword = releaseSigning.getValue(KEY_PASSWORD)
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("release")
        }
    }

    buildFeatures {
        compose = true
    }

    androidResources {
        generateLocaleConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }

    lint {
        error += "MissingTranslation"
        abortOnError = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2026.01.01")
    implementation(composeBom)
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.activity:activity-compose:1.12.4")
    implementation("androidx.appcompat:appcompat:1.7.1")
    implementation("androidx.core:core-ktx:1.17.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.10.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.10.0")
    implementation("androidx.navigation:navigation-compose:2.9.6")
    implementation("androidx.datastore:datastore-preferences:1.2.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.9.0")
    implementation("com.squareup.retrofit2:retrofit:3.0.0")
    implementation("com.squareup.retrofit2:converter-kotlinx-serialization:3.0.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")

    testImplementation("junit:junit:4.13.2")
    testImplementation("io.mockk:mockk:1.14.6")
    testImplementation("app.cash.turbine:turbine:1.2.1")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.2")
    testImplementation("com.squareup.okhttp3:mockwebserver:4.12.0")
    testImplementation("org.robolectric:robolectric:4.16")
    testImplementation(composeBom)
    testImplementation("androidx.compose.ui:ui-test-junit4")
    testImplementation("androidx.test:core:1.7.0")
    testImplementation("androidx.compose.ui:ui-test-manifest")
}
