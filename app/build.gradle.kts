// SPDX-License-Identifier: LicenseRef-MITNC-1.0
// Copyright (c) 2026 MagicianEW
// Licensed under the MIT + NO CLAUDE License (MITNC-1.0). See LICENSE.

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

android {
    namespace = "com.simplebookkeeper"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.simplebookkeeper"
        minSdk = 31
        targetSdk = 35
        versionCode = 409
        versionName = "v0.4.9"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        create("projectDebug") {
            storeFile = file("../debug.keystore")
            storePassword = "bookkeeper"
            keyAlias = "bookkeeper"
            keyPassword = "bookkeeper"
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("projectDebug")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = null
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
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
        buildConfig = true
    }

    lint {
        error += "RemoveWorkManagerInitializer"
    }

    // Room schema 导出目录：配合 @Database(exportSchema = true)
    ksp {
        arg("room.schemaLocation", "$projectDir/schemas")
    }

    testOptions {
        unitTests {
            // AppLogger 会调用 android.util.Log，纯 JVM 单元测试里没有实现。
            // 开启后未 mock 的 android 方法返回默认值而不是抛异常，
            // 这样 DataExporter 的跳过分支日志不会让测试假失败。
            isReturnDefaultValues = true
        }
    }

    packaging {
        jniLibs {
            // 关闭 legacy 压缩打包：.so 以 STORED 方式按 16KB 对齐写入 APK，
            // 满足 Android 15+ 16KB 页大小设备的原生库对齐要求
            useLegacyPackaging = false
        }
    }
}

dependencies {
    // Core
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.3")
    implementation("androidx.lifecycle:lifecycle-process:2.8.3")
    implementation("androidx.activity:activity-compose:1.9.1")

    // Compose BOM
    val composeBom = platform("androidx.compose:compose-bom:2024.06.00")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.material3:material3-window-size-class")
    debugImplementation("androidx.compose.ui:ui-tooling")

    // Navigation
    implementation("androidx.navigation:navigation-compose:2.7.7")

    // Room
    implementation("androidx.room:room-runtime:2.7.0")
    implementation("androidx.room:room-ktx:2.7.0")
    ksp("androidx.room:room-compiler:2.7.0")

    // SQLCipher (database encryption) — sqlcipher-android 4.6.1+ 支持 16KB 页对齐；
    // 4.10.0 是兼容 compileSdk 35 的较新版本（4.22.0 要求 compileSdk 36）
    implementation("net.zetetic:sqlcipher-android:4.10.0")
    implementation("androidx.sqlite:sqlite-ktx:2.7.0")

    // Security
    implementation("androidx.security:security-crypto:1.1.0-alpha06")
    implementation("androidx.biometric:biometric:1.1.0")

    // WorkManager
    implementation("androidx.work:work-runtime-ktx:2.9.0")

    // DataStore
    implementation("androidx.datastore:datastore-preferences:1.1.1")

    // OkHttp (WebDAV)
    implementation("com.squareup.okhttp3:okhttp:4.12.0")

    // Coroutines
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")

    // Zip4j (encrypted ZIP with AES-256)
    implementation("net.lingala.zip4j:zip4j:2.11.5")

    // Testing
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.mockito:mockito-core:5.11.0")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.8.1")
    testImplementation("androidx.arch.core:core-testing:2.2.0")
    testImplementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.8.3")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.6.1")
}

// 说明：README 中的版本号直接写死（README.md / README.en.md / README.zh-TW.md
// 第 5 行），发布时与本文件的 versionName 一并手动更新。
//
// 曾经用过一个 replaceReadmeVersion 任务在构建时自动改写 README，已移除：
// 构建过程修改受版本管理的源文件，会让每次构建都把工作区弄脏、产生无意义
// 的 diff，在 CI 里还可能与并发修改冲突。三个语言版本各改一行更省心。
