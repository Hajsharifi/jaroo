plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android") version "2.0.0"
    id("org.jetbrains.kotlin.plugin.compose") version "2.0.0"
    id("org.jetbrains.kotlin.plugin.serialization") version "2.0.0"
    id("com.google.devtools.ksp") version "2.0.0-1.0.24"
}

// Release signing comes only from the environment; nothing is hardcoded.
// Without it the release APK is left unsigned rather than silently signed with
// a password that lives in source control.
val releaseKeystore = rootProject.file("keystore/release.keystore")
val releaseStorePassword: String? = System.getenv("KEYSTORE_PASSWORD")
val releaseKeyPassword: String? = System.getenv("KEY_PASSWORD")
val releaseKeyAlias: String = System.getenv("KEY_ALIAS") ?: "jaroo"
val hasReleaseSigning = releaseKeystore.isFile &&
    !releaseStorePassword.isNullOrBlank() && !releaseKeyPassword.isNullOrBlank()

if (!hasReleaseSigning) {
    logger.warn(
        "Jaroo: release signing is unset; assembleRelease will produce an unsigned APK. " +
            "Set KEYSTORE_PASSWORD and KEY_PASSWORD to sign it."
    )
}

android {
    namespace = "ir.jaroo"
    compileSdk = 36

    defaultConfig {
        applicationId = "ir.jaroo"
        minSdk = 31
        targetSdk = 36
        versionCode = 31
        versionName = "1.1.0"
        vectorDrawables.useSupportLibrary = true
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildFeatures {
        compose = true
        viewBinding = true
    }

    // Migration tests replay the real exported schema, so the JSON files ship
    // on the unit-test classpath as well.
    sourceSets {
        getByName("test").resources.srcDir("$projectDir/schemas")
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1,LICENSE,NOTICE}*"
        }
        jniLibs {
            useLegacyPackaging = true
            pickFirsts += "**/liblitertlm_jni.so"
        }
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = releaseKeystore
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        debug {
            isDebuggable = true
            isMinifyEnabled = false
            isShrinkResources = false
        }
        release {
            // R8 was attempted in beta 17; on this 3.8 GB build box the
            // minifyReleaseWithR8 task kills the Gradle daemon (OOM), so it
            // stays off for reliable sideload builds. The keep rules are ready
            // in proguard-rules.pro for a machine with more RAM.
            isMinifyEnabled = false
            isShrinkResources = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = signingConfigs.findByName("release")
        }
    }

    lint {
        // LiteRT-LM ships Kotlin 2.4 metadata while this project compiles with
        // 2.0; lint's release analysis cannot read it and fails the build even
        // though compilation succeeds. The app is a personal sideload build,
        // so release lint is skipped rather than blocking every release.
        checkReleaseBuilds = false
        abortOnError = false
    }

    testOptions {
        unitTests.all {
            // Small build box: cap the test JVM and recycle it so Robolectric
            // and Room tests do not accumulate memory across the whole suite.
            it.maxHeapSize = "512m"
            it.forkEvery = 40
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
        // LiteRT-LM ships Kotlin 2.2+ metadata; this project compiles with 2.0.
        freeCompilerArgs += listOf(
            "-Xopt-in=kotlin.RequiresOptIn",
            "-Xskip-metadata-version-check"
        )
    }

    defaultConfig {
        ndk {
            abiFilters += listOf("arm64-v8a")
        }
    }
}

/*
 * LiteRT-LM depends on kotlinx-coroutines 1.11, whose Kotlin 2.2 metadata
 * Room 2.6's bundled kotlinx-metadata (max 2.0) cannot read. Pin the coroutines
 * version this project is already compiled and tested against.
 */
ksp {
    // Versioned Room schemas are the source of truth for migrations.
    arg("room.schemaLocation", "$projectDir/schemas")
}

configurations.all {
    resolutionStrategy.force(
        "org.jetbrains.kotlinx:kotlinx-coroutines-core:1.8.1",
        "org.jetbrains.kotlinx:kotlinx-coroutines-core-jvm:1.8.1",
        "org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1",
        // LiteRT-LM pulls Kotlin 2.4 stdlib/reflect; this project compiles with 2.0.
        "org.jetbrains.kotlin:kotlin-stdlib:2.0.0",
        "org.jetbrains.kotlin:kotlin-stdlib-jdk8:2.0.0",
        "org.jetbrains.kotlin:kotlin-reflect:2.0.0"
    )
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.10.01")

    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.4")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.4")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.8.4")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.4")
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    implementation("androidx.datastore:datastore-preferences:1.1.4")
    implementation("androidx.datastore:datastore-core:1.1.4")
    implementation("androidx.work:work-runtime-ktx:2.9.1")
    implementation("androidx.navigation:navigation-compose:2.8.4")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.material3:material3:1.3.1")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.animation:animation")
    implementation("io.coil-kt:coil-compose:2.6.0")
    implementation("io.coil-kt:coil-video:2.6.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.6.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    implementation("org.jetbrains.kotlinx:kotlinx-datetime:0.6.0")
    implementation("com.google.ai.edge.litertlm:litertlm-android:0.19.1")

    ksp("androidx.room:room-compiler:2.6.1")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.junit.jupiter:junit-jupiter:5.11.3")
    testImplementation("com.google.truth:truth:1.1.5")
    testImplementation("org.robolectric:robolectric:4.11")
    testImplementation("androidx.arch.core:core-testing:2.2.0")
    testImplementation("androidx.test:core:1.6.1")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.8.1")
    testImplementation("org.jetbrains.kotlin:kotlin-test:1.7.22")
    testImplementation("org.jetbrains.kotlin:kotlin-test-junit:1.7.22")
    testImplementation("io.mockk:mockk:1.13.12")
    testImplementation("com.squareup.okhttp3:mockwebserver:4.12.0")

    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.6.1")
    androidTestImplementation("androidx.work:work-testing:2.9.1")
}