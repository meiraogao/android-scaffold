package com.example.scaffold.buildlogic

import com.android.build.api.dsl.ApplicationExtension
import com.android.build.api.dsl.LibraryExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.api.JavaVersion
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinAndroidProjectExtension

private const val COMPILE_SDK = 36
private const val MIN_SDK = 26

private fun Project.configureKotlin() {
    extensions.configure<KotlinAndroidProjectExtension> {
        compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
    }
}

class AndroidApplicationConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("com.android.application")
        pluginManager.apply("org.jetbrains.kotlin.android")
        extensions.configure<ApplicationExtension> {
            compileSdk = COMPILE_SDK
            defaultConfig { minSdk = MIN_SDK; targetSdk = COMPILE_SDK; versionCode = 1; versionName = "0.1.0" }
            compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
            buildFeatures { compose = false; buildConfig = true }
            packaging { resources.excludes += "/META-INF/{AL2.0,LGPL2.1}" }
        }
        configureKotlin()
    }
}

class AndroidLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("com.android.library")
        pluginManager.apply("org.jetbrains.kotlin.android")
        extensions.configure<LibraryExtension> {
            compileSdk = COMPILE_SDK
            defaultConfig { minSdk = MIN_SDK; targetSdk = COMPILE_SDK; testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner" }
            compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
            buildFeatures { compose = false; buildConfig = true }
            packaging { resources.excludes += "/META-INF/{AL2.0,LGPL2.1}" }
        }
        configureKotlin()
    }
}
