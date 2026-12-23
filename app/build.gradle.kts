plugins { id("com.example.scaffold.android.application.compose") }

// 只注入非敏感服务地址；默认空值，Release 会明确失败，不内置真实域名或凭据。
val serviceBaseUrl = providers.gradleProperty("scaffoldBaseUrl").orElse("").get()
android {
    defaultConfig {
        buildConfigField("String", "API_BASE_URL", "\"" + serviceBaseUrl.replace("\\", "\\\\").replace("\"", "\\\"") + "\"")
    }
}

dependencies {
    implementation(project(":core:common"))
    implementation(project(":core:datastore"))
    implementation(project(":core:network"))
    implementation(project(":core:designsystem"))
    implementation(project(":feature:home"))
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.kotlinx.coroutines.core)
}
