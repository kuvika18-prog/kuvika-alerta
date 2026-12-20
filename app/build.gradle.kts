plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val supabaseUrl = providers.gradleProperty("SUPABASE_URL").orElse(providers.environmentVariable("SUPABASE_URL")).orElse("https://zthrmxltbntzxtsfkfwj.supabase.co")
val supabaseAnonKey = providers.gradleProperty("SUPABASE_ANON_KEY").orElse(providers.environmentVariable("SUPABASE_ANON_KEY")).orElse("sb_publishable_WLvX38g06hlmMH0x9AXtOw_KoWL1geQ")
val webhookUrl = providers.gradleProperty("KUVIKA_BANK_WEBHOOK_URL").orElse(providers.environmentVariable("KUVIKA_BANK_WEBHOOK_URL")).orElse("https://kuvika-baiyler-whapp-production.up.railway.app/api/webhooks/bank-alert")
val bankPackages = providers.gradleProperty("KUVIKA_ALLOWED_BANK_PACKAGES")
    .orElse(providers.environmentVariable("KUVIKA_ALLOWED_BANK_PACKAGES"))
    .orElse("com.sibsint.mcxwallet")

android {
    namespace = "ao.kuvika.alerta"
    compileSdk = 35

    defaultConfig {
        applicationId = "ao.kuvika.alerta"
        minSdk = 26
        targetSdk = 35
        versionCode = 2
        versionName = "1.1.0"
        buildConfigField("String", "SUPABASE_URL", "${supabaseUrl.get().toString().quoteForBuildConfig()}")
        buildConfigField("String", "SUPABASE_ANON_KEY", "${supabaseAnonKey.get().toString().quoteForBuildConfig()}")
        buildConfigField("String", "BANK_WEBHOOK_URL", "${webhookUrl.get().toString().quoteForBuildConfig()}")
        buildConfigField("String", "ALLOWED_BANK_PACKAGES", "${bankPackages.get().quoteForBuildConfig()}")
    }

    signingConfigs {
        create("release") {
            val storePath = System.getenv("ANDROID_KEYSTORE_PATH")
            if (!storePath.isNullOrBlank()) {
                storeFile = file(storePath)
                storePassword = System.getenv("ANDROID_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("ANDROID_KEY_ALIAS")
                keyPassword = System.getenv("ANDROID_KEY_PASSWORD")
            }
        }
    }
    buildTypes {
        getByName("release") {
            isMinifyEnabled = true
            signingConfig = signingConfigs.getByName("release")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    buildFeatures { compose = true; buildConfig = true }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}

fun String.quoteForBuildConfig(): String = "\"" + replace("\\", "\\\\").replace("\"", "\\\"") + "\""

dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.02.00"))
    implementation("androidx.activity:activity-compose:1.10.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.security:security-crypto:1.1.0-alpha06")
    // Required by Google Tink during R8 release minification.
    implementation("com.google.errorprone:error_prone_annotations:2.54.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.1")
    implementation("androidx.work:work-runtime-ktx:2.10.1")
    debugImplementation("androidx.compose.ui:ui-tooling")
}
