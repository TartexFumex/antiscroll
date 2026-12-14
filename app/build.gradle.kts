plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "app.antiscroll"
    compileSdk = 35

    defaultConfig {
        applicationId = "app.antiscroll"
        minSdk = 26
        targetSdk = 35
        // Fournis par la CI de release (voir .github/workflows/release.yml).
        versionCode = System.getenv("ANTISCROLL_VERSION_CODE")?.toIntOrNull() ?: 1
        versionName = System.getenv("ANTISCROLL_VERSION_NAME") ?: "0.1.0-dev"
    }

    // Signature de release : active seulement si la CI fournit le keystore.
    val releaseKeystore = System.getenv("ANTISCROLL_KEYSTORE_PATH")?.let { file(it) }
    signingConfigs {
        if (releaseKeystore != null && releaseKeystore.exists()) {
            create("release") {
                storeFile = releaseKeystore
                storePassword = System.getenv("ANTISCROLL_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("ANTISCROLL_KEY_ALIAS")
                keyPassword = System.getenv("ANTISCROLL_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfigs.findByName("release")?.let { signingConfig = it }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }
    testOptions {
        unitTests.isReturnDefaultValues = true
        unitTests.isIncludeAndroidResources = true
        // Robolectric télécharge son Android (android-all) au premier test. Maven Central
        // renvoie souvent 429 aux runners CI : on passe par le miroir Google de Maven Central.
        unitTests.all {
            it.systemProperty("robolectric.dependency.repo.url", "https://maven-central.storage-download.googleapis.com/maven2/")
            it.systemProperty("robolectric.dependency.repo.id", "google-maven-central")
        }
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2025.04.00")
    implementation(composeBom)
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.savedstate:savedstate-ktx:1.2.1")
    implementation("androidx.datastore:datastore-preferences:1.1.4")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.1")

    testImplementation("junit:junit:4.13.2")
    // Vrai org.json pour les tests JVM (celui d'Android n'est qu'un bouchon).
    testImplementation("org.json:json:20240303")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.1")
    // Tests d'interface Compose sans téléphone (Robolectric)
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("androidx.test.ext:junit:1.2.1")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
