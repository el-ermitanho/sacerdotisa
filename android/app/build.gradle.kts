import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.davidsant7e.sacerdotisa"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.davidsant7e.sacerdotisa"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }
}

// Arcanos UI: tema y recursos desde el submódulo (en la raíz del repo, junto a android/ y windows/).
val arcanosUi = rootProject.file("../tema/arcanos-ui/salidas/android")
androidComponents {
    onVariants { variante ->
        variante.sources.kotlin?.addStaticSourceDirectory(arcanosUi.path)
        variante.sources.res?.addStaticSourceDirectory(arcanosUi.resolve("res").path)
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

// La interfaz es Compose con Arcanos UI; el motor y el servicio siguen sin librerías.
dependencies {
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui.text.google.fonts)
    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
}
