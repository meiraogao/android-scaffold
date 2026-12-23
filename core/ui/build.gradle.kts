plugins { id("org.jetbrains.kotlin.plugin.compose")
    id("com.example.scaffold.android.library") }

android { buildFeatures { compose = true }
    namespace = "com.example.scaffold.ui" }
dependencies {
    api(project(":core:designsystem"))
    api(libs.androidx.lifecycle.runtime.compose)
}
