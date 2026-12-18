plugins {
    alias(libs.plugins.android.application)
    id("com.google.devtools.ksp") version "2.3.14"
}

android {
    namespace = "com.example.listenyourmusic"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.example.listenyourmusic"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }


    buildFeatures {
        viewBinding = true // menggantikan compose = true untuk UI XML
    }
}

dependencies {
    // Core Android & UI XML (Material 3 + ConstraintLayout)
    implementation(libs.androidx.core.ktx)
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.constraintlayout:constraintlayout:2.2.1")

    //Lifecycle & ViewModel
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.11.0")

    //Navigation Component (Pindah antar layar home, Search, Libary)
    implementation("androidx.navigation:navigation-fragment-ktx:2.8.5")
    implementation("androidx.navigation:navigation-ui-ktx:2.8.5")

    //Androidx Media3 (ExoPlayer + Background Mediasession)
    val media3Version = "1.5.1"
    implementation("androidx.media3:media3-exoplayer:$media3Version")
    implementation("androidx.media3:media3-session:$media3Version")
    implementation("androidx.media3:media3-ui:$media3Version")

    //estetika Spotify x Apple Music
    implementation("com.github.Dimezis:BlurView:version-2.0.5")
    implementation("androidx.palette:palette-ktx:1.0.0")
    implementation("io.coil-kt:coil:2.7.0")

    implementation("androidx.recyclerview:recyclerview:1.3.2")

    // Networking (Retrofit + Gson + OkHttp Logging)
    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.squareup.retrofit2:converter-gson:2.11.0")
    implementation("com.squareup.okhttp3:logging-interceptor:4.12.0")

    //Testing bawaan
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)

    val roomVersion = "2.8.5"
    implementation("androidx.room:room-runtime:$roomVersion")
    implementation("androidx.room:room-ktx:$roomVersion")
    ksp("androidx.room:room-compiler:$roomVersion")
}