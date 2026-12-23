import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
}

// Configuration values are supplied locally, not committed to a source ZIP.
val atikLocalProperties = Properties().apply {
    val localFile = rootProject.file("local.properties")
    if (localFile.isFile) localFile.inputStream().use(::load)
}
fun asBuildString(raw: String): String = "\"" + raw.replace("\\", "\\\\").replace("\"", "\\\"") + "\""


android {
    namespace = "com.kelompok7.atik"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.kelompok7.atik"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField(
            "String", "ATIK_SUPABASE_URL",
            asBuildString(atikLocalProperties.getProperty("ATIK_SUPABASE_URL", "").trim())
        )
        buildConfigField(
            "String", "ATIK_SUPABASE_PUBLISHABLE_KEY",
            asBuildString(atikLocalProperties.getProperty("ATIK_SUPABASE_PUBLISHABLE_KEY", "").trim())
        )

        val admobAppId = atikLocalProperties.getProperty("ATIK_ADMOB_APP_ID", "").trim()
            .ifEmpty { "ca-app-pub-3940256099942544~3347511713" }
        manifestPlaceholders["admobAppId"] = admobAppId

        val admobBannerHome = atikLocalProperties.getProperty("ATIK_ADMOB_BANNER_HOME", "").trim()
            .ifEmpty { "ca-app-pub-3940256099942544/6300978111" }
        resValue("string", "admob_banner_home", admobBannerHome)
    }

    val releaseStorePath = atikLocalProperties.getProperty("ATIK_STORE_FILE", "").trim()
    val hasReleaseSigning = releaseStorePath.isNotEmpty() && rootProject.file(releaseStorePath).isFile
    if (hasReleaseSigning) {
        signingConfigs {
            create("release") {
                storeFile = rootProject.file(releaseStorePath)
                storePassword = atikLocalProperties.getProperty("ATIK_STORE_PASSWORD", "")
                keyAlias = atikLocalProperties.getProperty("ATIK_KEY_ALIAS", "")
                keyPassword = atikLocalProperties.getProperty("ATIK_KEY_PASSWORD", "")
            }
        }
    }

    buildTypes {
        release {
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
            optimization {
                enable = false
            }
        }
    }
    buildFeatures {
        buildConfig = true
        resValues = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation(libs.androidx.activity.ktx)
    implementation("androidx.browser:browser:1.8.0")
    implementation("com.journeyapps:zxing-android-embedded:4.3.0")
    implementation("com.google.zxing:core:3.5.3")
    implementation("org.maplibre.gl:android-sdk:11.5.1")
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.core.ktx)
    implementation(libs.material)
    implementation("com.google.android.gms:play-services-ads:23.6.0")
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
}