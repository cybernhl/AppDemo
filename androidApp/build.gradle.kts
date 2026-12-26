import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    // AGP 9 內建 Kotlin，不再套 org.jetbrains.kotlin.android。
    alias(libs.plugins.compose.compiler)
}

android {
    // namespace 與 shared（org.connectbot）區隔，避免 R 類別衝突；
    // applicationId 沿用原版 ConnectBot，debug 加 .debug 後綴。
    namespace = "org.connectbot.app"
    // shared 0.A.A 內含 termlib 0.4.0（AAR 要求 compileSdk 37.1），
    // API 37 起 platform 帶 minor 版號，須明示 minorApiLevel。
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "org.connectbot"
        minSdk = 24
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            matchingFallbacks.add("release")
        }
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_17
    }
}

dependencies {
    // ConnectBot 跨平台 UI library（connectcmpbot_rust，JitPack 發布）。
    // KMP metadata 會依 Android variant 解析到 shared-android aar，
    // shared-communication 為其傳遞依賴。
    implementation("com.github.cybernhl.connectcmpbot_rust:shared:0.A.A")
    implementation(libs.androidx.activity.compose)
}
