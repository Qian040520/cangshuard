import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

val localProperties = Properties().apply {
    val localFile = rootProject.file("local.properties")
    if (localFile.exists()) {
        localFile.inputStream().use { load(it) }
    }
}

android {
    namespace = "com.cangshu"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.cangshu"
        minSdk = 26
        targetSdk = 37
        versionCode = 5
        versionName = "2.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        create("release") {
            val storeFilePath = localProperties.getProperty("RELEASE_STORE_FILE")
            // 缺失时指向不存在的占位文件：release 签名任务会显式失败，
            // 避免静默产出「装不上/渠道拒收」的未签名包。debug 不涉及此配置，不受影响。
            storeFile = file(storeFilePath ?: "missing-release-keystore.jks")
            storePassword = localProperties.getProperty("RELEASE_STORE_PASSWORD") ?: ""
            keyAlias = localProperties.getProperty("RELEASE_KEY_ALIAS") ?: ""
            keyPassword = localProperties.getProperty("RELEASE_KEY_PASSWORD") ?: ""
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.getByName("release")
            // 开启代码压缩 + 资源缩减 + 混淆（R8），Gson 相关 keep 规则见 src/main/keepRules/rules.keep
            optimization {
                enable = true
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
    }
    androidResources {
        // GGUF 模型已量化，APK 打包不二次压缩，加快加载并支持 mmap
        noCompress += "gguf"
    }
}

// Room schema 导出位置：app/schemas/（需提交进 Git，作为迁移校验基线）
ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    // Room
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)

    // Navigation
    implementation(libs.navigation.compose)

    // Charts (Vico) - 趋势图改为 Canvas 自绘，降低 API 版本风险
    // implementation(libs.vico.compose.m3)
    // implementation(libs.vico.core)

    // Images (Coil)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)

    // OCR（快捷记账：离线中文识别）
    implementation(libs.mlkit.text.recognition.chinese)

    // Utils
    implementation(libs.gson)

    // 本地 LLM（llama.cpp 的 Kotlin 封装，纯离线推理）
    implementation(libs.llamatik)

    // Splash
    implementation(libs.core.splashscreen)

    // Location
    implementation(libs.play.services.location)

    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
