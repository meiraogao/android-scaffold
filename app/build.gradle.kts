plugins { id("org.jetbrains.kotlin.plugin.compose")
    id("com.example.scaffold.android.application") }

android { buildFeatures { compose = true }
    namespace = "com.example.scaffold" }

dependencies {
    implementation(project(":core:datastore"))
    implementation(project(":core:network"))
    implementation(project(":core:designsystem"))
    implementation(project(":core:ui"))
    implementation(project(":feature:home"))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.navigation.compose)
}
