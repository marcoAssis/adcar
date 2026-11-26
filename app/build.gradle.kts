import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

// namespace = pacote do código (R, classes); applicationId = identidade na loja: nunca muda depois do 1º upload.
val appPackage = "br.app.king.plateoff"
val storeId = "br.app.king.adcar"

android {
    namespace = appPackage
    compileSdk = 37

    // Lançamento: inglês (fallback), português do Brasil e espanhol. Tira do APK traduções de outros idiomas das bibliotecas.
    androidResources {
        localeFilters += listOf("en", "pt", "es")
        generateLocaleConfig = true
        // O modelo é mapeado direto do APK (MappedByteBuffer): não pode ser comprimido.
        noCompress += "tflite"
    }

    defaultConfig {
        applicationId = storeId
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // Assinatura de release vem de ../chaves/keystore.properties (fora do repositório). Sem ele o release sai sem assinatura.
    val keystoreFile = rootProject.file("../chaves/keystore.properties")
    if (keystoreFile.exists()) {
        val keystore = Properties().apply { keystoreFile.reader().use { load(it) } }
        signingConfigs {
            create("release") {
                storeFile = file(keystore.getProperty("storeFile"))
                storePassword = keystore.getProperty("storePassword")
                keyAlias = keystore.getProperty("keyAlias")
                keyPassword = keystore.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfigs.findByName("release")?.let { signingConfig = it }
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
    }
    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)
    implementation(libs.androidx.exifinterface)
    implementation(libs.androidx.datastore.preferences)
    // Inferência local do detector de placas (API Interpreter). Sem GPU/NPU até haver benchmark (plano 1.2, seção 5).
    implementation(libs.litert)
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.junit)
    // org.json real nos testes JVM (o android.jar só traz stubs).
    testImplementation(libs.org.json)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
