plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.android.legacy.kapt)
}

android {
    namespace = "com.clawbot.ai.baselib"
    compileSdk = 37

    defaultConfig {
        minSdk = 25
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        consumerProguardFiles("consumer-rules.pro")
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        aidl = true
    }
    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
}

dependencies {

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.material)
    implementation(libs.androidx.security.crypto)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.core)
    api(libs.okhttp)
    api(libs.okhttp.sse)
    api(libs.mmkv)
    api(libs.gson)
    api(libs.glide)
    kapt(libs.compiler) // Glide annotation processor requires kapt
//    api(libs.search)
//    api(libs.location)
    api(libs.logging.interceptor)
    // Modification of the introduction of Room related dependencies
    implementation(libs.androidx.room.ktx)
    implementation(libs.androidx.paging.common) {
        exclude(group = "com.intellij", module = "annotations")
    }
    implementation(libs.androidx.room.paging)
    implementation(libs.androidx.compose.material.core)

    // Move the Room compiler to the kapt scope
    kapt(libs.androidx.room.compiler)
    kapt(libs.kotlin.metadata.jvm)

    implementation(libs.kotlinx.serialization.json)
    implementation(libs.shizuku.api)

    testImplementation(libs.junit)
    testImplementation("org.robolectric:robolectric:4.17")
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
}
