plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// Versão: vem da tag no CI (-Pnoinstause.version=0.2.0); localmente, o padrão abaixo.
// O versionCode sai da versão (0.2.0 → 200) para sempre crescer junto com ela: o Android só
// instala uma atualização por cima se o versionCode não for menor.
val appVersion = providers.gradleProperty("noinstause.version").getOrElse("0.2.0")
val appVersionCode = appVersion.split('.').map { it.toInt() }.let { (major, minor, patch) ->
    major * 10_000 + minor * 100 + patch
}

android {
    namespace = "com.noinstause"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.noinstause"
        minSdk = 29
        targetSdk = 35
        versionCode = appVersionCode
        versionName = appVersion
    }

    // Chave de release fora do repositório: ~/.gradle/gradle.properties (NOINSTAUSE_*)
    val releaseKeystore = providers.gradleProperty("NOINSTAUSE_KEYSTORE").orNull
    signingConfigs {
        if (releaseKeystore != null) {
            create("release") {
                storeFile = file(releaseKeystore)
                storePassword = providers.gradleProperty("NOINSTAUSE_KEYSTORE_PASSWORD").get()
                keyAlias = providers.gradleProperty("NOINSTAUSE_KEY_ALIAS").get()
                keyPassword = storePassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release")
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
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons)
    debugImplementation(libs.androidx.compose.ui.tooling)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.junit)
}
