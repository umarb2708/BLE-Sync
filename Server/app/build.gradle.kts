plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.blesync.watch"
    compileSdk = 26  // Android 8.0 for watch compatibility

    defaultConfig {
        applicationId = "com.blesync.watch"
        minSdk = 26  // Android 8.0
        targetSdk = 26  // Android 8.0
        versionCode = 1
        versionName = "1.0"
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
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }
    
    kotlinOptions {
        jvmTarget = "1.8"
    }
    
    buildFeatures {
        viewBinding = true
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.3.2")  // Compatible with API 26
    implementation("androidx.appcompat:appcompat:1.2.0")
    implementation("com.google.android.material:material:1.2.1")
    implementation("androidx.constraintlayout:constraintlayout:2.0.4")
    implementation("androidx.recyclerview:recyclerview:1.1.0")
    
    // Coroutines
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.5.2")
    
    // JSON
    implementation("com.google.code.gson:gson:2.8.9")
    
    // Lifecycle
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.2.0")
    
    testImplementation("junit:junit:4.13.2")
}
