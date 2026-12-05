plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("io.github.takahirom.roborazzi")
}

android {
    namespace = "dev.pankajkhannade.nexus"
    compileSdk = 35

    defaultConfig {
        applicationId = "dev.pankajkhannade.nexus"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"
        // Opt-in daily counts upload (Upload.kt, backend/metrics-worker). Override: -PnexusMetricsUrl=https://...
        val metricsUrl = (project.findProperty("nexusMetricsUrl") as String?) ?: "https://nexus-metrics.safe2eat-api.workers.dev/v1/daily"
        buildConfigField("String", "METRICS_URL", "\"$metricsUrl\"")
        // Explain this screen, layer 2, route 2 (Gemma 3n download). Hidden unless all three are set and the
        // runtime is compiled in (-PnexusGemma=true). See docs/decisions.md, 5 Dec 2026.
        val gemmaUrl = (project.findProperty("nexusGemmaUrl") as String?).orEmpty()
        val gemmaSha = (project.findProperty("nexusGemmaSha256") as String?).orEmpty().lowercase()
        val gemmaBytes = (project.findProperty("nexusGemmaBytes") as String?)?.toLongOrNull() ?: 0L
        buildConfigField("String", "GEMMA_MODEL_URL", "\"$gemmaUrl\"")
        buildConfigField("String", "GEMMA_MODEL_SHA256", "\"$gemmaSha\"")
        buildConfigField("long", "GEMMA_MODEL_BYTES", "${gemmaBytes}L")
    }

    // The Gemma runtime (MediaPipe LLM Inference, ~26 MB native per ABI) is opt-in at build time so the
    // default sideload APK stays under 25 MB. src/nogemma/ is a stub; src/gemma/ is the real thing.
    val gemmaRuntime = (project.findProperty("nexusGemma") as String?) == "true"
    sourceSets["main"].java.srcDir(if (gemmaRuntime) "src/gemma/java" else "src/nogemma/java")

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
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

    testOptions {
        unitTests {
            // Robolectric needs merged resources (strings in en/hi/mr, theme) on the JVM.
            isIncludeAndroidResources = true
            all {
                // Real Android graphics on the JVM, needed for screenshots and accurate layout.
                it.systemProperty("robolectric.graphicsMode", "NATIVE")
                it.systemProperty("robolectric.pixelCopyRenderMode", "hardware")
                // Fork per CPU half; each fork pays Robolectric startup once, then reuses it.
                it.maxParallelForks = (Runtime.getRuntime().availableProcessors() / 2).coerceAtLeast(1)
                it.maxHeapSize = "2g"
            }
        }
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.10.01")
    implementation(composeBom)
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.datastore:datastore-preferences:1.1.1")
    implementation("androidx.core:core-ktx:1.15.0")
    // Per-app language on Android 8-12 (AppCompatDelegate.setApplicationLocales).
    implementation("androidx.appcompat:appcompat:1.7.0")
    // On-device text recognition for shared screenshots (bundled models, no download, no network).
    implementation("com.google.mlkit:text-recognition:16.0.1")
    implementation("com.google.mlkit:text-recognition-devanagari:16.0.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    // Explain this screen, layer 2: Gemini Nano through ML Kit GenAI (AICore). beta2 is the newest release
    // built for Kotlin 2.0; beta3+ need Kotlin 2.3 (docs/decisions.md, 5 Dec 2026).
    implementation("com.google.mlkit:genai-prompt:1.0.0-beta2")
    if ((project.findProperty("nexusGemma") as String?) == "true") {
        implementation("com.google.mediapipe:tasks-genai:0.10.35")
        // MPImage / BitmapImageBuilder for the picture in a vision prompt.
        implementation("com.google.mediapipe:tasks-core:0.10.35")
    }
    // Opt-in daily metrics upload: runs once a day with backoff, survives restarts.
    implementation("androidx.work:work-runtime-ktx:2.9.1")
    debugImplementation("androidx.compose.ui:ui-tooling")
    testImplementation("junit:junit:4.13.2")
    // Fast JVM UI tests: Compose test rule on Robolectric, plus Roborazzi screenshots.
    testImplementation(composeBom)
    testImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
    testImplementation("org.robolectric:robolectric:4.16")
    testImplementation("androidx.test:core-ktx:1.6.1")
    testImplementation("androidx.test.ext:junit-ktx:1.2.1")
    testImplementation("androidx.work:work-testing:2.9.1")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.60.0")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.60.0")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-junit-rule:1.60.0")
}

// Host tests run on the debug variant only: halves `./gradlew test`, and Compose UI tests need the
// debug-only ui-test-manifest (ComponentActivity) anyway.
androidComponents {
    beforeVariants(selector().withBuildType("release")) { variant ->
        (variant as com.android.build.api.variant.HasUnitTestBuilder).enableUnitTest = false
    }
}
