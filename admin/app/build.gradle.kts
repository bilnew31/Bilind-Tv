plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.bilind.admin"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.bilind.admin"
        minSdk = 24
        targetSdk = 35
        versionCode = (project.findProperty("buildNumber") as String?)?.toIntOrNull() ?: 1
        versionName = "1.1"
        buildConfigField("String", "REPO", "\"bilnew31/Bilind-Tv\"")
        // بۆ تاقیکرنێ: -Pbranch=test-... دا کو لیستا ڕاستەقینە نەهێتە گوهۆڕین
        buildConfigField("String", "BRANCH", "\"${(project.findProperty("branch") as String?) ?: "main"}\"")
    }
    buildFeatures { buildConfig = true }

    signingConfigs {
        create("release") {
            val ks = System.getenv("BILIND_KEYSTORE")
            if (ks != null) {
                storeFile = file(ks)
                storePassword = System.getenv("BILIND_KEYSTORE_PASSWORD")
                keyAlias = "bilindtv"
                keyPassword = System.getenv("BILIND_KEYSTORE_PASSWORD")
            }
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            isDebuggable = false
            signingConfig = signingConfigs.getByName("release")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    lint { abortOnError = false }
}

dependencies {
    val media3 = "1.4.1"
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.activity:activity-ktx:1.9.3")
    implementation("androidx.webkit:webkit:1.12.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    implementation("androidx.media3:media3-exoplayer:$media3")
    implementation("androidx.media3:media3-exoplayer-hls:$media3")
    implementation("androidx.media3:media3-ui:$media3")
    implementation("androidx.media3:media3-datasource:$media3")
}
