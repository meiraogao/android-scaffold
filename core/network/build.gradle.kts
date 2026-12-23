plugins { id("com.example.scaffold.android.library") }

android { namespace = "com.example.scaffold.network" }
dependencies {
    implementation(project(":core:common"))
    api(project(":core:result"))
    implementation(libs.kotlinx.coroutines.core)
}
