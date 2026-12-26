plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.google.services)
}

// Google's public sample IDs. Debug builds always use these; release builds must override them
// (gradle.properties or -P): admobAppId, admobBannerId, admobNativeId, admobInterstitialId, admobRewardedId.
val testAppId = "ca-app-pub-3940256099942544~3347511713"
val testBannerId = "ca-app-pub-3940256099942544/9214589741"
val testNativeId = "ca-app-pub-3940256099942544/2247696110"
val testInterstitialId = "ca-app-pub-3940256099942544/1033173712"
val testRewardedId = "ca-app-pub-3940256099942544/5224354917"
fun prop(name: String, fallback: String) = (project.findProperty(name) as String?) ?: fallback

android {
    namespace = "com.app.spacesaver"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "com.app.spacesaver"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        debug {
            manifestPlaceholders["admobAppId"] = testAppId
            buildConfigField("String", "AD_BANNER", "\"$testBannerId\"")
            buildConfigField("String", "AD_NATIVE", "\"$testNativeId\"")
            buildConfigField("String", "AD_INTERSTITIAL", "\"$testInterstitialId\"")
            buildConfigField("String", "AD_REWARDED", "\"$testRewardedId\"")
        }
        release {
            manifestPlaceholders["admobAppId"] = prop("admobAppId", testAppId)
            buildConfigField("String", "AD_BANNER", "\"${prop("admobBannerId", testBannerId)}\"")
            buildConfigField("String", "AD_NATIVE", "\"${prop("admobNativeId", testNativeId)}\"")
            buildConfigField("String", "AD_INTERSTITIAL", "\"${prop("admobInterstitialId", testInterstitialId)}\"")
            buildConfigField("String", "AD_REWARDED", "\"${prop("admobRewardedId", testRewardedId)}\"")
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

// Release must not ship with Google's sample ad IDs.
tasks.register("checkReleaseAdIds") {
    doLast {
        val ids = listOf("admobAppId" to testAppId, "admobBannerId" to testBannerId,
            "admobNativeId" to testNativeId, "admobInterstitialId" to testInterstitialId,
            "admobRewardedId" to testRewardedId)
        val bad = ids.filter { (name, test) -> prop(name, test) == test }.map { it.first }
        check(bad.isEmpty()) { "Release build still uses Google test ad IDs for: $bad" }
    }
}
tasks.matching { it.name == "preReleaseBuild" }.configureEach { dependsOn("checkReleaseAdIds") }

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.core.ktx)
    implementation(libs.play.services.ads)
    implementation(libs.google.ump)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.config)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}