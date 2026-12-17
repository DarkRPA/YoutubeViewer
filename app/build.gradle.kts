plugins {
    id("com.android.application")
}

android {
    namespace = "com.eryos.youtuberviewer"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.eryos.youtuberviewer"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
    }

    splits {
        abi {
            // Un APK por arquitectura: arm64 para dispositivos reales, x86_64 para el emulador.
            // Python + ffmpeg + QuickJS ocupan ~50 MB por ABI, un APK universal duplicaría el tamaño.
            isEnable = true
            reset()
            include("arm64-v8a", "x86_64")
            isUniversalApk = false
        }
    }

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

    testOptions {
        unitTests {
            // Robolectric necesita los recursos de la app para las capturas de los minijuegos
            isIncludeAndroidResources = true
        }
    }

    packaging {
        jniLibs {
            // youtubedl-android necesita que las librerías nativas se extraigan al disco
            useLegacyPackaging = true
        }
    }
}

// Empaqueta la carpeta adblock-rules/ como assets/adblock (reglas iniciales y modo offline)
val bundleAdBlockRules = tasks.register<Sync>("bundleAdBlockRules") {
    from(rootProject.file("adblock-rules")) {
        include("*.json", "*.txt", "*.css", "*.js")
    }
    into(layout.buildDirectory.dir("generated/adblockAssets/adblock"))
}

android.sourceSets.getByName("main").assets.srcDir(layout.buildDirectory.dir("generated/adblockAssets"))

tasks.named("preBuild") {
    dependsOn(bundleAdBlockRules)
}

dependencies {
    implementation("androidx.appcompat:appcompat:1.7.1")
    implementation("com.google.android.material:material:1.13.0")
    implementation("androidx.webkit:webkit:1.14.0")
    implementation("androidx.preference:preference:1.2.1")
    implementation("androidx.work:work-runtime:2.10.5")
    implementation("androidx.recyclerview:recyclerview:1.4.0")
    implementation("androidx.swiperefreshlayout:swiperefreshlayout:1.1.0")
    implementation("androidx.viewpager2:viewpager2:1.1.0")
    implementation("androidx.constraintlayout:constraintlayout:2.2.1")
    implementation("androidx.fragment:fragment:1.8.9")
    implementation("com.github.bumptech.glide:glide:4.16.0")

    implementation("androidx.media3:media3-exoplayer:1.8.0")
    implementation("androidx.media3:media3-ui:1.8.0")
    implementation("androidx.media3:media3-exoplayer-hls:1.8.0")
    implementation("androidx.media3:media3-datasource-okhttp:1.8.0")

    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.squareup.okhttp3:okhttp-dnsoverhttps:4.12.0")
    implementation("com.google.code.gson:gson:2.13.2")

    implementation("io.github.junkfood02.youtubedl-android:library:0.18.1")
    implementation("io.github.junkfood02.youtubedl-android:ffmpeg:0.18.1")

    testImplementation("junit:junit:4.13.2")
    // Solo para las capturas de los minijuegos (MiniGameScreenshotTest, opcional)
    testImplementation("org.robolectric:robolectric:4.14.1")
}

// Opcional para entornos aislados (como el sandbox del agente): HOME alternativo para la caché de Robolectric y
// reenvío del proxy de Gradle a la JVM de los tests (Robolectric descarga allí su android-all la primera vez).
tasks.withType<Test>().configureEach {
    val alternativeTestHome = System.getenv("TEST_JVM_USER_HOME")
    if (alternativeTestHome != null) {
        systemProperty("user.home", alternativeTestHome)
        systemProperty("java.io.tmpdir", System.getProperty("java.io.tmpdir"))
    }
    for (proxyProperty in listOf("https.proxyHost", "https.proxyPort", "https.proxyUser", "https.proxyPassword",
            "http.proxyHost", "http.proxyPort", "http.proxyUser", "http.proxyPassword", "jdk.http.auth.tunneling.disabledSchemes")) {
        val value = System.getProperty(proxyProperty)
        if (value != null) systemProperty(proxyProperty, value)
    }
    val screenshots = System.getenv("MINIGAME_SCREENSHOTS")
    if (screenshots != null) environment("MINIGAME_SCREENSHOTS", screenshots)
}
