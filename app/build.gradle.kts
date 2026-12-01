plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}
android {
    namespace = "app.cellu"
    compileSdk = 35
    defaultConfig {
        applicationId = "app.cellu"
        minSdk = 26
        targetSdk = 35
        val v = (System.getenv("CELLU_VERSION") ?: "0.1.0").removePrefix("v")
        val p = v.split(".").map { it.toIntOrNull() ?: 0 } + listOf(0, 0, 0)
        versionCode = p[0] * 10000 + p[1] * 100 + p[2]
        versionName = v
    }
    signingConfigs {
        create("release") {
            val ks = System.getenv("CELLU_KEYSTORE")
            if (ks != null) {
                storeFile = file(ks); storePassword = System.getenv("CELLU_STORE_PASSWORD")
                keyAlias = System.getenv("CELLU_KEY_ALIAS") ?: "cellu"; keyPassword = System.getenv("CELLU_KEY_PASSWORD")
            }
        }
    }
    buildTypes { release {
        if (System.getenv("CELLU_KEYSTORE") != null) signingConfig = signingConfigs.getByName("release")
 isMinifyEnabled = true; proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt")) } }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true; buildConfig = true }
}
dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.work:work-runtime-ktx:2.9.1")
    implementation("androidx.core:core-ktx:1.13.1")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}
