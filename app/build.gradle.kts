import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    id("com.google.gms.google-services")
}

android {
    namespace = "com.voice33.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.voice33.app"
        minSdk = 24
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"

        // Resolve AGORA_APP_ID with explicit precedence:
        // 1) local.properties (developer-local), 2) Gradle property (gradle.properties / -P), 3) empty.
        val localAgoraAppId = providers.gradleProperty("AGORA_APP_ID_LOCAL").orNull
            ?: run {
                val localFile = rootProject.file("local.properties")
                if (localFile.exists()) {
                    Properties().apply {
                        localFile.inputStream().use { input -> load(input) }
                    }.getProperty("AGORA_APP_ID")
                } else null
            }

        val globalAgoraAppId = providers.gradleProperty("AGORA_APP_ID").orNull

        val rawAgoraAppId = (localAgoraAppId ?: globalAgoraAppId ?: "")
        val agoraAppId = rawAgoraAppId.trim().trim('"')
        val agoraAppIdSource = when {
            !localAgoraAppId.isNullOrBlank() -> "local.properties"
            !globalAgoraAppId.isNullOrBlank() -> "gradle.properties"
            else -> "missing"
        }

        buildConfigField("String", "AGORA_APP_ID", "\"$agoraAppId\"")
        buildConfigField("String", "AGORA_APP_ID_SOURCE", "\"$agoraAppIdSource\"")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(platform("com.google.firebase:firebase-bom:33.9.0"))
    implementation("com.google.firebase:firebase-auth")
    implementation("com.google.firebase:firebase-database")

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.coil.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    
    // Add Material Icons
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.compose.material:material-icons-extended")

    implementation(libs.agora.rtc)
    implementation(libs.google.play.services.auth)

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
