plugins { id("org.jetbrains.kotlin.plugin.compose")
    id("com.example.scaffold.android.library") }

android { buildFeatures { compose = true }
    namespace = "com.example.scaffold.designsystem" }
dependencies {
    api(platform(libs.androidx.compose.bom))
    api(libs.androidx.compose.material3)
    api(libs.androidx.compose.ui)
    api(libs.androidx.compose.ui.tooling.preview)
}
