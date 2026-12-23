plugins { `kotlin-dsl` }
dependencies {
    implementation(libs.android.gradle.plugin)
    implementation(libs.kotlin.gradle.plugin)
    implementation(libs.kotlin.compose.gradle.plugin)
}

gradlePlugin {
    plugins {
        register("androidApplication") {
            id = "com.example.scaffold.android.application"
            implementationClass = "com.example.scaffold.buildlogic.AndroidApplicationConventionPlugin"
        }
        register("androidLibrary") {
            id = "com.example.scaffold.android.library"
            implementationClass = "com.example.scaffold.buildlogic.AndroidLibraryConventionPlugin"
        }
        register("androidApplicationCompose") {
            id = "com.example.scaffold.android.application.compose"
            implementationClass = "com.example.scaffold.buildlogic.AndroidApplicationComposeConventionPlugin"
        }
        register("androidLibraryCompose") {
            id = "com.example.scaffold.android.library.compose"
            implementationClass = "com.example.scaffold.buildlogic.AndroidLibraryComposeConventionPlugin"
        }
    }
}
