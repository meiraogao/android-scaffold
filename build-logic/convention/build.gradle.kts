plugins { `kotlin-dsl` }
dependencies {
    implementation("com.android.tools.build:gradle:8.13.2")
    implementation("org.jetbrains.kotlin:kotlin-gradle-plugin:2.3.20")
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
    }
}
