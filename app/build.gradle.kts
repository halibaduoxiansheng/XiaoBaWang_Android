plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.harley.xiaobawang"

    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.harley.xiaobawang"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0.0"
    }

    buildTypes {
        release {
            // 个人使用，不开启混淆，避免 WebView 注入接口被裁掉
            optimization {
                enable = false
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        // GameActivity 里用 BuildConfig.DEBUG 判断是否开启 WebView 远程调试
        buildConfig = true
    }

    androidResources {
        // ROM 本身已经是二进制，不再压缩，避免运行时反复解压
        noCompress += "nes"
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    debugImplementation(libs.androidx.compose.ui.tooling)

    // WebViewAssetLoader：把 assets 映射成 https 源，解决本地 ROM 的 XHR 跨域限制
    implementation(libs.androidx.webkit)
}
