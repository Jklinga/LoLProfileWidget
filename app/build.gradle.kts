plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.jklinga.lolprofilewidget"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.jklinga.lolprofilewidget"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
    }
}
