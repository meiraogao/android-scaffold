plugins { id("org.jetbrains.kotlin.plugin.compose")
    id("com.example.scaffold.android.library") }

android { buildFeatures { compose = true }
    namespace = "com.example.scaffold.feature.home" }

dependencies {
    implementation(project(":core:common"))
    implementation(project(":core:result"))
    implementation(project(":core:network"))
    implementation(project(":core:datastore"))
    implementation(project(":core:designsystem"))
    implementation(project(":core:ui"))
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.kotlinx.coroutines.core)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
