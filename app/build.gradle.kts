import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    // AGP 9 ships built-in Kotlin support, so no org.jetbrains.kotlin.android here.
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// Google Play gets the app bundle, and it must not contain a donation link. Building a bundle leaves
// the Ko-fi code and texts out; every APK build (F-Droid, GitHub, Run in Android Studio) has them.
val forPlay = gradle.startParameter.taskNames.any { it.substringAfterLast(':').startsWith("bundle") }

// The check above only sees the names as typed, so an abbreviation such as `bR` would slip through.
// The task graph has the real tasks: stop before a bundle with the Ko-fi link gets built.
gradle.taskGraph.whenReady {
    val buildsBundle = allTasks.any { it.project == project && it.name.matches(Regex("package.*Bundle")) }
    if (buildsBundle && !forPlay) {
        throw GradleException(
            "This bundle would contain the Ko-fi link, which is not allowed on Google Play. " +
                "Write the task name out in full, e.g. ./gradlew bundleRelease"
        )
    }
}

android {
    sourceSets["main"].apply {
        kotlin.srcDir(if (forPlay) "src/supportOff/kotlin" else "src/supportOn/kotlin")
        if (!forPlay) res.srcDir("src/supportOn/res")
    }

    namespace = "com.olaf.rereminder"
    compileSdk = libs.versions.compileSdk.get().toInt()

    defaultConfig {
        applicationId = "com.olaf.rereminder"
        minSdk = libs.versions.minSdk.get().toInt()
        targetSdk = libs.versions.targetSdk.get().toInt()
        versionCode = 11
        versionName = "4.3"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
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

    buildFeatures {
        compose = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    // Provides the Theme.Material3.DayNight parent used by the manifest theme.
    implementation(libs.material)

    // Reminders are persisted as a JSON file.
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.reorderable)

    // Lifecycle / ViewModel
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)

    // Jetpack Compose
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.animation)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.graphics.shapes)
    implementation(libs.androidx.compose.material.icons.extended)

    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    // Testing
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}
