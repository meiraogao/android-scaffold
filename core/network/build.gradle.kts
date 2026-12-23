plugins { id("com.example.scaffold.android.library") }

dependencies {
    implementation(project(":core:common"))
    api(project(":core:result"))
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.okhttp)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.okhttp.mockwebserver)
}
