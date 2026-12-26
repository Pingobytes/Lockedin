import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("com.google.devtools.ksp")
}

android {
    namespace = "com.lockedin.morning"
    compileSdk = 35

    defaultConfig {
        // Same ID as before, so new builds install over the old app.
        applicationId = "com.lockedin.morning"
        minSdk = 26
        targetSdk = 35
        // Build number from GitHub (matches the "build-N" release), so the app can tell when an update exists.
        val run = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1
        versionCode = 100 + run
        versionName = "3.0 (build-$run)"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // Optional local preview can coexist with the signed release and uses separate storage.
    val sideBySide = providers.gradleProperty("sideBySide").orNull == "true"

    // The app is in English. Without this, every library brings its words in 80 more languages.
    androidResources { localeFilters += "en" }

    // A fixed signing key (from GitHub secrets) so new builds install over old ones.
    val ksFile = rootProject.file("keystore.jks")
    signingConfigs {
        if (ksFile.exists()) {
            create("fixed") {
                storeFile = ksFile
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = "lockedin"
                keyPassword = System.getenv("KEYSTORE_PASSWORD")
            }
        }
    }

    buildTypes {
        // CI publishes the "debug" APK (the workflow runs assembleDebug), so this type is fully
        // optimized: no debugger, R8 shrinking and the baseline profile. It starts and scrolls
        // many times faster than a real debug build.
        debug {
            isDebuggable = false
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (ksFile.exists()) signingConfig = signingConfigs.getByName("fixed")
        }
        // For local debugging only: ./gradlew assembleDev
        create("dev") {
            if (sideBySide) applicationIdSuffix = ".preview"
            isDebuggable = true
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += listOf("debug")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = if (ksFile.exists()) signingConfigs.getByName("fixed") else signingConfigs.getByName("debug")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    if (sideBySide) sourceSets.getByName("dev").res.srcDir("src/preview/res")

    packaging {
        resources.excludes += setOf("/META-INF/{AL2.0,LGPL2.1}", "DebugProbesKt.bin",
            "/META-INF/*.version", "/META-INF/**/*.version", "/META-INF/*.kotlin_module", "**/*.kotlin_builtins", "**/*.kotlin_metadata", "/*.properties", "/META-INF/**/LICENSE*")
        // Phones are ARM. The x86_64 copies (17 KB, 7 KB packed) are for the test emulator on GitHub and for Chromebooks.
        jniLibs.excludes += setOf("lib/x86/**",
            // The engine of the human voice is only for 64-bit ARM (7 MB packed). Old phones keep the voice of Android, see Human.can.
            "lib/armeabi-v7a/libonnxruntime*.so", "lib/x86_64/libonnxruntime*.so")
        jniLibs.useLegacyPackaging = true
    }
}

// One declaration per preference, compiled into plain getters and setters. Each
// application process used to construct a delegate and property reference per key.
val generatePreferences by tasks.registering {
    val schemas = layout.projectDirectory.dir("src/main/preferences")
    val source = layout.buildDirectory.dir("generated/sources/preferences")
    inputs.dir(schemas).withPathSensitivity(PathSensitivity.RELATIVE)
    outputs.dir(source)
    doLast {
        val defaults = mapOf("String" to "\"\"", "Strings" to "\"\"", "Int" to "0", "Long" to "0L", "Boolean" to "false")
        val file = source.get().file("com/lockedin/morning/data/Preferences.kt").asFile
        file.parentFile.mkdirs()
        file.bufferedWriter().use { out ->
            out.appendLine("package com.lockedin.morning.data")
            for (model in listOf("Settings", "LockState")) {
                out.appendLine("abstract class ${model}Values(prefs: android.content.SharedPreferences) : KvStore(prefs) {")
                schemas.file("$model.prefs").asFile.forEachLine { line ->
                    // Each row is a key, a type and an optional Kotlin default expression.
                    if (line.isBlank() || line.startsWith("/") || line.trimStart().startsWith("*")) {
                        out.appendLine(line)
                    } else {
                        val fields = line.split(' ', limit = 3)
                        val (key, kind) = fields
                        val fallback = fields.getOrNull(2) ?: defaults.getValue(kind)
                        val type = if (kind == "Strings") "Set<String>" else kind
                        val read = when (kind) {
                            "String" -> "string"
                            "Strings" -> "strings"
                            else -> "sp.get$kind"
                        }
                        out.appendLine("    var $key: $type")
                        out.appendLine("        get() = $read(\"$key\", $fallback)")
                        out.appendLine("        set(value) = put(\"$key\", value)")
                    }
                }
                out.appendLine("}")
            }
        }
    }
}

kotlin {
    sourceSets.getByName("main").kotlin.srcDir(generatePreferences)
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
        // Kotlin already checks null at compile time. These run-time checks only add code.
        freeCompilerArgs.addAll("-Xno-param-assertions", "-Xno-call-assertions", "-Xno-receiver-assertions")
    }
}

composeCompiler {
    // Names of composables for the profiler. Nobody profiles the published app.
    includeTraceMarkers.set(false)
    includeSourceInformation.set(false)
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2025.05.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.animation:animation")
    "devImplementation"("androidx.compose.ui:ui-tooling")
    implementation("androidx.profileinstaller:profileinstaller:1.4.1")

    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.0")
    implementation("androidx.lifecycle:lifecycle-process:2.9.0")
    implementation("androidx.navigation:navigation-compose:2.9.0")

    implementation("androidx.room:room-runtime:2.7.1")
    implementation("androidx.room:room-ktx:2.7.1")
    ksp("androidx.room:room-compiler:2.7.1")

    // Runs the speech model of the human voice on the phone (MIT licence).
    implementation("com.microsoft.onnxruntime:onnxruntime-android:1.22.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.8.1")

    // Barcode scanner ("prove you are up") and text reader (book pages, PDFs) of Google Play services. Only the types that talk to
    // them come from here: core/PlayModule.kt, core/ScanActivity.kt and learn/Photo.kt. Keep this exact version, its names change.
    implementation("com.google.android.gms:play-services-base:18.9.0")
    implementation("com.google.android.gms:play-services-mlkit-text-recognition-common:19.1.1") {
        exclude(group = "com.google.mlkit")
        exclude(group = "com.google.android.datatransport")
        exclude(group = "com.google.firebase")
    }
    // Places: focus starts when you arrive (core/PlaceWatch.kt).
    implementation("com.google.android.gms:play-services-location:21.4.0")
    // The AI on the phone, with no key (learn/Nano.kt). Without the parts that send usage logs to Google: the empty classes in
    // com/google/android/datatransport take their place.
    implementation("com.google.mlkit:genai-prompt:1.0.0") {
        exclude(group = "com.google.android.datatransport", module = "transport-runtime")
        exclude(group = "com.google.android.datatransport", module = "transport-backend-cct")
    }
    // Instant notices for friends and study invites (core/Push.kt).
    implementation("com.google.firebase:firebase-messaging:26.0.3") {
        // Sends usage logs to Google. Messaging works without it.
        exclude(group = "com.google.android.datatransport", module = "transport-runtime")
        exclude(group = "com.google.android.datatransport", module = "transport-backend-cct")
    }

    testImplementation("junit:junit:4.13.2")
    // Android's own JSON classes are empty in unit tests.
    testImplementation("org.json:json:20240303")
}

// On GitHub the unit tests run before the APK is ready. If a test fails, there is no release.
if (System.getenv("CI") != null) tasks.matching { it.name == "assembleDebug" }.configureEach { dependsOn("testDebugUnitTest") }
