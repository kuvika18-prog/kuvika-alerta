plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val supabaseUrl = providers.gradleProperty("SUPABASE_URL")
    .orElse(providers.environmentVariable("SUPABASE_URL")).orElse("").map(String::trim)
val supabaseAnonKey = providers.gradleProperty("SUPABASE_ANON_KEY")
    .orElse(providers.environmentVariable("SUPABASE_ANON_KEY")).orElse("").map(String::trim)
val webhookUrl = providers.gradleProperty("KUVIKA_BANK_WEBHOOK_URL")
    .orElse(providers.environmentVariable("KUVIKA_BANK_WEBHOOK_URL"))
    .orElse("https://kuvika-baiyler-whapp-production.up.railway.app/api/webhooks/bank-alert")
val bankPackages = providers.gradleProperty("KUVIKA_ALLOWED_BANK_PACKAGES")
    .orElse(providers.environmentVariable("KUVIKA_ALLOWED_BANK_PACKAGES"))
    .orElse("com.sibsint.mcxwallet")
val firebaseAppId = providers.gradleProperty("FIREBASE_APP_ID")
    .orElse(providers.environmentVariable("FIREBASE_APP_ID")).orElse("")
val firebaseApiKeyInput = providers.gradleProperty("FIREBASE_API_KEY")
    .orElse(providers.environmentVariable("FIREBASE_API_KEY")).orElse("")
val firebaseProjectId = providers.gradleProperty("FIREBASE_PROJECT_ID")
    .orElse(providers.environmentVariable("FIREBASE_PROJECT_ID")).orElse("")
val firebaseSenderId = providers.gradleProperty("FIREBASE_MESSAGING_SENDER_ID")
    .orElse(providers.environmentVariable("FIREBASE_MESSAGING_SENDER_ID")).orElse("")
val firebaseApiKey = firebaseApiKeyInput.map { input ->
    val trimmed = input.trim()
    if (trimmed.startsWith("{")) {
        Regex("\\\"current_key\\\"\\s*:\\s*\\\"([^\\\"]+)\\\"")
            .find(trimmed)?.groupValues?.getOrNull(1).orEmpty()
    } else trimmed
}

android {
    namespace = "ao.kuvika.alerta"
    compileSdk = 35

    defaultConfig {
        applicationId = "ao.kuvika.alerta"
        minSdk = 26
        targetSdk = 35
        versionCode = 6
        versionName = "3.0.2"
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

    buildFeatures { compose = true; buildConfig = false }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}

fun String.quoteForKotlin(): String = "\"" + replace("\\", "\\\\").replace("\"", "\\\"") + "\""

val generatedConfigDir = layout.buildDirectory.dir("generated/source/config/main")
val generateAppConfig = tasks.register("generateAppConfig") {
    outputs.dir(generatedConfigDir)
    doLast {
        val output = generatedConfigDir.get().file("ao/kuvika/alerta/BuildConfig.kt").asFile
        output.parentFile.mkdirs()
        output.writeText(
            """
            package ao.kuvika.alerta

            object BuildConfig {
                const val APPLICATION_ID = ${android.defaultConfig.applicationId!!.quoteForKotlin()}
                const val VERSION_NAME = ${android.defaultConfig.versionName!!.quoteForKotlin()}
                const val VERSION_CODE = ${android.defaultConfig.versionCode}
                const val SUPABASE_URL = ${supabaseUrl.get().quoteForKotlin()}
                const val SUPABASE_ANON_KEY = ${supabaseAnonKey.get().quoteForKotlin()}
                const val BANK_WEBHOOK_URL = ${webhookUrl.get().quoteForKotlin()}
                const val ALLOWED_BANK_PACKAGES = ${bankPackages.get().quoteForKotlin()}
                const val FIREBASE_APP_ID = ${firebaseAppId.get().quoteForKotlin()}
                const val FIREBASE_API_KEY = ${firebaseApiKey.get().quoteForKotlin()}
                const val FIREBASE_PROJECT_ID = ${firebaseProjectId.get().quoteForKotlin()}
                const val FIREBASE_SENDER_ID = ${firebaseSenderId.get().quoteForKotlin()}
            }
            """.trimIndent()
        )
    }
}

android.sourceSets.getByName("main").java.srcDir(generatedConfigDir)
tasks.named("preBuild").configure { dependsOn(generateAppConfig) }

tasks.register("verifySupabaseConfig") {
    doLast {
        check(supabaseUrl.get().startsWith("https://") && supabaseUrl.get().length > "https://".length) {
            "SUPABASE_URL não foi configurada como URL HTTPS válida"
        }
        check(supabaseAnonKey.get().isNotBlank()) {
            "SUPABASE_ANON_KEY não foi configurada"
        }
        println("Supabase público validado: URL HTTPS e anon key presentes")
    }
}

tasks.register("verifyFirebaseConfig") {
    doLast {
        check(firebaseAppId.get() == "1:165475401219:android:a0169f1e61ee1315efd836") {
            "FIREBASE_APP_ID não corresponde à aplicação Android Kuvika Alerta"
        }
        check(firebaseProjectId.get() == "kuvika-alerta") {
            "FIREBASE_PROJECT_ID não corresponde ao projeto esperado"
        }
        check(firebaseSenderId.get() == "165475401219") {
            "FIREBASE_MESSAGING_SENDER_ID não corresponde ao projeto esperado"
        }
        check(firebaseApiKey.get().isNotBlank()) { "FIREBASE_API_KEY não foi configurada ou não contém current_key válido" }
        check(android.defaultConfig.applicationId == "ao.kuvika.alerta") {
            "applicationId não corresponde ao package Firebase"
        }
        println("Firebase público validado para ao.kuvika.alerta / kuvika-alerta")
    }
}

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
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("com.google.firebase:firebase-messaging:24.1.2")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.10.1")
    debugImplementation("androidx.compose.ui:ui-tooling")
}
