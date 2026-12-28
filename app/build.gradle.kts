plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "dev.realitech.hashcloud"
    compileSdk = 36

    defaultConfig {
        applicationId = "dev.realitech.hashcloud"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"
        for (key in listOf("SUPABASE_URL", "SUPABASE_KEY", "GOOGLE_WEB_CLIENT_ID", "LEGAL_BASE_URL")) {
            buildConfigField("String", key, "\"${(project.findProperty(key) as String?).orEmpty()}\"")
        }
        buildConfigField("boolean", "PLUS_ENABLED", (project.findProperty("PLUS_ENABLED") as String?) ?: "false")
    }

    // Set by the release workflow or a private local environment; without them the build stays unsigned.
    val keystore: String? = System.getenv("HASHCLOUD_KEYSTORE")
    if (keystore != null) {
        signingConfigs.create("release") {
            storeFile = file(keystore)
            storePassword = System.getenv("HASHCLOUD_KEYSTORE_PASSWORD")
            keyAlias = "hashcloud"
            keyPassword = System.getenv("HASHCLOUD_KEYSTORE_PASSWORD")
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    lint {
        // Reports producers that do assign value (bug in the check bundled with Compose 1.7).
        disable += "ProduceStateDoesNotAssignValue"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.navigation:navigation-compose:2.8.5")
    implementation("androidx.work:work-runtime-ktx:2.10.5")
    implementation("androidx.credentials:credentials:1.3.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.3.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")
    implementation("com.google.zxing:core:3.5.3")
    debugImplementation("androidx.compose.ui:ui-tooling")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}
