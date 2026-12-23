plugins { id("com.example.scaffold.android.library") }

android { namespace = "com.example.scaffold.common" }
dependencies { implementation(libs.kotlinx.coroutines.core) }
