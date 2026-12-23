package com.example.scaffold.buildlogic

import com.android.build.api.dsl.ApplicationExtension
import com.android.build.api.dsl.LibraryExtension
import org.gradle.api.JavaVersion
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.getByType
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinAndroidProjectExtension

private fun Project.version(name: String) = extensions.getByType<VersionCatalogsExtension>()
    .named("libs").findVersion(name).get().requiredVersion

/** module path 是唯一命名源；重命名包前只需统一修改这里的前缀。 */
private fun Project.moduleNamespace(): String = if (path == ":app") "com.example.scaffold" else {
    "com.example.scaffold." + path.removePrefix(":").removePrefix("core:").replace(':', '.').replace('-', '_')
}

private fun Project.configureKotlin() {
    extensions.configure<KotlinAndroidProjectExtension> {
        jvmToolchain(17)
        compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
    }
}

class AndroidApplicationConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("com.android.application")
        pluginManager.apply("org.jetbrains.kotlin.android")
        extensions.configure<ApplicationExtension> {
            namespace = moduleNamespace()
            compileSdk = version("compileSdk").toInt()
            defaultConfig {
                applicationId = "com.example.scaffold"
                minSdk = version("minSdk").toInt()
                targetSdk = version("targetSdk").toInt()
                versionCode = version("appVersionCode").toInt()
                versionName = version("appVersionName")
            }
            compileOptions {
                sourceCompatibility = JavaVersion.VERSION_17
                targetCompatibility = JavaVersion.VERSION_17
            }
            buildFeatures { buildConfig = true }
            packaging { resources.excludes += "/META-INF/{AL2.0,LGPL2.1}" }
            buildTypes.getByName("release") {
                isMinifyEnabled = true
                isShrinkResources = true
                proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            }
            // 本地默认输出 unsigned 包；四个环境变量齐全时才启用签名，绝不回退到 debug 密钥。
            val signingValues = listOf("SCAFFOLD_KEYSTORE_PATH", "SCAFFOLD_KEYSTORE_PASSWORD", "SCAFFOLD_KEY_ALIAS", "SCAFFOLD_KEY_PASSWORD")
                .map { providers.environmentVariable(it).orNull }
            require(signingValues.all { it.isNullOrBlank() } || signingValues.all { !it.isNullOrBlank() }) {
                "Release 签名必须同时提供四个 SCAFFOLD_KEYSTORE/KEY 环境变量"
            }
            if (signingValues.all { !it.isNullOrBlank() }) {
                signingConfigs.create("release") {
                    storeFile = rootProject.file(signingValues[0]!!)
                    storePassword = signingValues[1]
                    keyAlias = signingValues[2]
                    keyPassword = signingValues[3]
                }
                buildTypes.getByName("release").signingConfig = signingConfigs.getByName("release")
            }
        }
        configureKotlin()
    }
}

class AndroidLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("com.android.library")
        pluginManager.apply("org.jetbrains.kotlin.android")
        extensions.configure<LibraryExtension> {
            namespace = moduleNamespace()
            compileSdk = version("compileSdk").toInt()
            // 未配置 androidTest 源集与依赖前不声明虚假的测试 runner。
            defaultConfig { minSdk = version("minSdk").toInt() }
            compileOptions {
                sourceCompatibility = JavaVersion.VERSION_17
                targetCompatibility = JavaVersion.VERSION_17
            }
            packaging { resources.excludes += "/META-INF/{AL2.0,LGPL2.1}" }
        }
        configureKotlin()
    }
}

class AndroidApplicationComposeConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("com.example.scaffold.android.application")
        pluginManager.apply("org.jetbrains.kotlin.plugin.compose")
        extensions.configure<ApplicationExtension> { buildFeatures { compose = true } }
    }
}

class AndroidLibraryComposeConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("com.example.scaffold.android.library")
        pluginManager.apply("org.jetbrains.kotlin.plugin.compose")
        extensions.configure<LibraryExtension> { buildFeatures { compose = true } }
    }
}
