import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("kotlin-kapt")
    id("kotlin-parcelize")
}

android {
    namespace = "com.geetha.geetha"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.geetha.geetha"
        minSdk = 24
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        
        // NDK ABI filters to reduce APK size
        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
        }
        
        // Read API keys from local.properties (do not commit keys to repo)
        val localProperties = Properties()
        val localPropertiesFile = project.rootProject.file("local.properties")
        if (localPropertiesFile.exists()) {
            localProperties.load(localPropertiesFile.inputStream())
        }
        
        // Required API keys
        val openaiApiKey = localProperties.getProperty("OPENAI_API_KEY", "")
        val serperApiKey = localProperties.getProperty("SERPER_API_KEY", "")
        
        // Optional API keys
        val openweatherKey = localProperties.getProperty("OPENWEATHER_KEY", "")
        val googleGeocodeKey = localProperties.getProperty("GOOGLE_GEOCODE_KEY", "")
        val youtubeApiKey = localProperties.getProperty("YOUTUBE_API_KEY", "")
        
        // Demo mode flag
        val demoMode = localProperties.getProperty("DEMO_MODE", "false").toBoolean()
        
        // Backward compatibility - support old keys
        val bingSearchKey = localProperties.getProperty("BING_SEARCH_KEY", "")
        val googleSearchKey = localProperties.getProperty("GOOGLE_SEARCH_KEY", "")
        val googleSearchEngineId = localProperties.getProperty("GOOGLE_SEARCH_ENGINE_ID", "")
        
        // Inject into BuildConfig
        buildConfigField("String", "OPENAI_API_KEY", "\"$openaiApiKey\"")
        buildConfigField("String", "SERPER_API_KEY", "\"$serperApiKey\"")
        buildConfigField("String", "OPENWEATHER_KEY", "\"$openweatherKey\"")
        buildConfigField("String", "GOOGLE_GEOCODE_KEY", "\"$googleGeocodeKey\"")
        buildConfigField("String", "YOUTUBE_API_KEY", "\"$youtubeApiKey\"")
        buildConfigField("Boolean", "DEMO_MODE", "$demoMode")
        
        // Backward compatibility
        buildConfigField("String", "BING_SEARCH_KEY", "\"$bingSearchKey\"")
        buildConfigField("String", "GOOGLE_SEARCH_KEY", "\"$googleSearchKey\"")
        buildConfigField("String", "GOOGLE_SEARCH_ENGINE_ID", "\"$googleSearchEngineId\"")
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = signingConfigs.getByName("debug")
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
        viewBinding = true
        buildConfig = true
    }

    // Disable JDK image transform to fix build issues
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
        // Handle duplicate native libraries from ML Kit
        jniLibs {
            useLegacyPackaging = true
            pickFirsts += listOf(
                "lib/**/libimage_processing_util_jni.so",
                "lib/**/liblanguage_id_l2c_jni.so",
                "lib/**/libmlkit_google_ocr_pipeline.so",
                "lib/**/libmlkitcommonpipeline.so",
                "lib/**/libtensorflowlite_gpu_jni.so",
                "lib/**/libtensorflowlite_jni.so",
                "lib/**/libtranslate_jni.so"
            )
        }
    }
}

dependencies {
    // Core Android dependencies
    implementation("androidx.core:core-ktx:1.12.0")
    implementation("androidx.appcompat:appcompat:1.6.1")
    implementation("com.google.android.material:material:1.11.0")
    implementation("androidx.constraintlayout:constraintlayout:2.1.4")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.7.0")
    implementation("androidx.lifecycle:lifecycle-livedata-ktx:2.7.0")
    implementation("androidx.activity:activity-ktx:1.8.2")
    implementation("androidx.fragment:fragment-ktx:1.6.2")
    
    // CameraX
    implementation("androidx.camera:camera-core:1.3.1")
    implementation("androidx.camera:camera-camera2:1.3.1")
    implementation("androidx.camera:camera-lifecycle:1.3.1")
    implementation("androidx.camera:camera-view:1.3.1")
    
    // TensorFlow Lite
    implementation("org.tensorflow:tensorflow-lite:2.14.0")
    implementation("org.tensorflow:tensorflow-lite-gpu:2.14.0")
    implementation("org.tensorflow:tensorflow-lite-support:0.4.4")
    implementation("org.tensorflow:tensorflow-lite-metadata:0.4.4")
    
    // ML Kit
    implementation("com.google.mlkit:object-detection:17.0.0")
    implementation("com.google.mlkit:text-recognition:16.0.0")
    implementation("com.google.mlkit:translate:17.0.1")
    implementation("com.google.mlkit:language-id:17.0.4")
    
    // Tesseract OCR (optional fallback)
    // implementation("com.rmtheis:tess-two:9.1.0")
    
    // Speech Recognition and TTS
    implementation("com.google.android.gms:play-services-mlkit-text-recognition:19.0.0")
    
    // Play Services Location
    implementation("com.google.android.gms:play-services-location:21.0.1")
    
    // Networking
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.squareup.retrofit2:retrofit:2.9.0")
    implementation("com.squareup.retrofit2:converter-gson:2.9.0")
    implementation("com.squareup.okhttp3:logging-interceptor:4.12.0")
    
    // JSON parsing
    implementation("com.google.code.gson:gson:2.10.1")
    
    // Coroutines
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.7.3")
    
    // Image processing
    implementation("androidx.exifinterface:exifinterface:1.3.7")
    
    // Permissions
    implementation("com.karumi:dexter:6.2.3")
    
    // Testing
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.1.5")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.5.1")
}


