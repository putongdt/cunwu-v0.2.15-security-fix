plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.village.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.village.app"
        minSdk = 24
        targetSdk = 36
        versionCode = 17
        versionName = "0.2.15"

        // 默认正式版（DEMO=false，连真实服务器）；打演示包显式加 -Pdemo=true
        val demo = (project.findProperty("demo") ?: "false").toString()
        buildConfigField("boolean", "DEMO", demo)
        if (demo == "true") {
            applicationIdSuffix = ".demo"
            versionNameSuffix = "-演示"
        }
    }

    signingConfigs {
        create("release") {
            storeFile = file("../keystore/village.jks")
            // 口令不再硬编码在源码里：构建时用 -PstorePassword=... -PkeyPassword=... 或环境变量传入
            storePassword = (project.findProperty("storePassword")
                ?: System.getenv("VILLAGE_STORE_PASSWORD") ?: "").toString()
            keyAlias = (project.findProperty("keyAlias") ?: "village").toString()
            keyPassword = (project.findProperty("keyPassword")
                ?: System.getenv("VILLAGE_KEY_PASSWORD") ?: "").toString()
        }
    }

    buildTypes {
        debug {
            // 调试包不混淆，方便看堆栈
            isMinifyEnabled = false
        }
        release {
            // 混淆默认关闭：必须先在自己的真机上把混淆包跑一遍再开（-Pminify=true）
            isMinifyEnabled = (project.findProperty("minify") ?: "false").toString() == "true"
            isShrinkResources = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true; buildConfig = true }
    packaging { resources.excludes += "/META-INF/{AL2.0,LGPL2.1}" }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.2")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.2")
    implementation(platform("androidx.compose:compose-bom:2024.06.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    debugImplementation("androidx.compose.ui:ui-tooling")
}
