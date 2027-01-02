plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.bilind.tv"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.bilind.tv"
        minSdk = 23          // Android 6+ (موبایل و تیڤی)
        targetSdk = 35
        // ژمارەیا وەشانێ ژ GitHub (run number) دهێت، دا ئەپ بزانیت کەنگی نووکرن هەیە
        versionCode = (project.findProperty("buildNumber") as String?)?.toIntOrNull() ?: 1
        versionName = "6.5"

        // ⬇️ لینکێ channels.json ل سەر هۆستینگا تە – پشتی بەلاڤکرنا ماڵپەڕی بگوهۆڕە
        // ⬇️ AdMob: نوکە ناسنامەیێت تاقیکرنێ یێت Google نە. پشتی ڤەکرنا ئەکاونتێ AdMob، یێت خۆ ل ڤێرێ دانە.
        // AdMob ڕاگرتییە. بۆ ڤەکرنێ: true و ناسنامەیێت خۆ دانە
        buildConfigField("boolean", "ADS_ENABLED", "false")
        manifestPlaceholders["admobAppId"] = "ca-app-pub-3940256099942544~3347511713"
        buildConfigField("String", "ADMOB_BANNER", "\"ca-app-pub-3940256099942544/9214589741\"")
        buildConfigField("String", "ADMOB_INTERSTITIAL", "\"ca-app-pub-3940256099942544/1033173712\"")
        buildConfigField("String", "UPDATE_API", "\"https://api.github.com/repos/bilnew31/Bilind-Tv/releases/latest\"")
        buildConfigField("String", "CHANNELS_URL", "\"${(project.findProperty("channelsUrl") as String?) ?: "https://raw.githubusercontent.com/bilnew31/Bilind-Tv/main/web/channels.json"}\"")
    }

    buildFeatures { buildConfig = true }

    // کلیلا ڕاستەقینە: ژ GitHub Secrets دهێت (KEYSTORE_BASE64 + KEYSTORE_PASSWORD)، چ جاران نەکەڤیتە د repoیێ دا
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
            isMinifyEnabled = false   // R8 پاشی، دا کێشە دروست نەبن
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
    implementation("androidx.recyclerview:recyclerview:1.3.2")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    implementation("androidx.media3:media3-exoplayer:$media3")
    implementation("androidx.media3:media3-exoplayer-hls:$media3")
    implementation("androidx.media3:media3-ui:$media3")
    implementation("androidx.media3:media3-datasource:$media3")
    implementation("io.coil-kt:coil:2.7.0")
    implementation("androidx.palette:palette-ktx:1.0.0")
    implementation("com.google.android.gms:play-services-ads:23.6.0")   // AdMob   // لۆگۆیێت کەنالان
}
