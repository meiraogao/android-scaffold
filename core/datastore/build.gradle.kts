plugins { id("com.example.scaffold.android.library") }

android { namespace = "com.example.scaffold.datastore" }
dependencies {
    api(libs.androidx.datastore.preferences)
    implementation(libs.androidx.core.ktx)
}
