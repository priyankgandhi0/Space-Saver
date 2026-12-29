plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.google.services)
}

// The only ad ID in the app is the AdMob app ID: the manifest needs it at build time. Debug uses
// Google's sample app ID; release needs the real one in gradle.properties or -P (admobAppId).
// All ad unit IDs come from Remote Config (`admob_android`); none are in the app.
val testAppId = "ca-app-pub-3940256099942544~3347511713"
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
        }
        release {
            manifestPlaceholders["admobAppId"] = prop("admobAppId", testAppId)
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

// Room writes one JSON per database version here. Commit these files: they are what a future
// migration is tested against.
ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

// Release must not ship with Google's sample AdMob app ID. The check is worked out while
// configuring, so the task itself only holds a plain value (the configuration cache cannot store
// references to this script).
val releaseAppIdIsTest = prop("admobAppId", testAppId) == testAppId
tasks.register("checkReleaseAdIds") {
    val bad = releaseAppIdIsTest
    doLast {
        check(!bad) { "Release build still uses Google's test AdMob app ID: set admobAppId in gradle.properties" }
    }
}
tasks.matching { it.name == "preReleaseBuild" }.configureEach { dependsOn("checkReleaseAdIds") }

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.text.google.fonts)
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
    // Android's org.json is a stub in local unit tests; this is the real implementation.
    testImplementation(libs.json)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}