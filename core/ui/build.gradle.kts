plugins { id("com.example.scaffold.android.library.compose") }
dependencies {
    api(project(":core:designsystem"))
    debugImplementation(libs.androidx.compose.ui.tooling)
}
