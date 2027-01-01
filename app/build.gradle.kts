import java.util.Properties
import java.io.FileInputStream

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "dev.zax4r0.droidmode"
    compileSdk = 37

    defaultConfig {
        applicationId = "dev.zax4r0.droidmode"
        minSdk = 26
        targetSdk = 36
        versionCode = 41
        versionName = "1.3.6"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    val keystorePropertiesFile = rootProject.file("keystore.properties")
    val keystoreProperties = Properties()
    if (keystorePropertiesFile.exists()) {
        keystoreProperties.load(FileInputStream(keystorePropertiesFile))
    }

    signingConfigs {
        create("release") {
            if (keystorePropertiesFile.exists()) {
                val storeFilePath = keystoreProperties.getProperty("storeFile") ?: "release.jks"
                storeFile = file(storeFilePath)
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            } else if (!System.getenv("KEYSTORE_FILE").isNullOrBlank()) {
                storeFile = file(System.getenv("KEYSTORE_FILE")!!)
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KEY_ALIAS")
                keyPassword = System.getenv("KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("release")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            applicationIdSuffix = ""
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlin {
        jvmToolchain(17)
        compilerOptions {
            optIn.addAll(
                "androidx.compose.material3.ExperimentalMaterial3ExpressiveApi",
                "androidx.compose.material3.ExperimentalMaterial3Api",
                "androidx.compose.foundation.layout.ExperimentalLayoutApi"
            )
        }
    }

    buildFeatures {
        compose = true
    }
}

val copySidecarTemplateTask = tasks.register<Copy>("copySidecarTemplate") {
    dependsOn(":sidecar:assembleRelease")
    from(project(":sidecar").layout.buildDirectory.dir("outputs/apk/release")) {
        include("sidecar-release*.apk")
    }
    into("src/main/assets")
    rename { "sidecar_template.apk" }
}

tasks.named("preBuild") {
    dependsOn(copySidecarTemplateTask)
}

dependencies {
    implementation("androidx.core:core-ktx:1.19.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.0")

    val composeBom = platform("androidx.compose:compose-bom:2026.09.00")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.ui:ui-text-google-fonts")
    implementation("androidx.compose.material3:material3:1.5.0")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.graphics:graphics-shapes:1.0.1")

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")

    // Native Porter SDK (with Shizuku fallback compatibility)
    implementation("com.github.d4rken-org.porter-api:sdk-extras:0.9.1")
    implementation("com.github.d4rken-org.porter-api:shizuku-compat:0.9.1")

    // Hidden API access (connect to a saved Wi-Fi network through Shizuku)
    implementation("org.lsposed.hiddenapibypass:hiddenapibypass:6.1")

    // On-device APK synthesis and signing for Freezer Sidecar
    implementation("io.github.reandroid:ARSCLib:1.4.0")
    implementation("com.android.tools.build:apksig:8.7.3")

    // Shared zax4r0 suite IPC contract
    implementation("dev.zax4r0.suite:suite-ipc:1.0.0")

    testImplementation("junit:junit:4.13.2")
    debugImplementation("androidx.compose.ui:ui-tooling")
}
