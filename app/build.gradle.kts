import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// Secrets live in local.properties (git-ignored), e.g.  key=RGAPI-...
val localProps = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
// Falls back to an env var (e.g. RIOT_API_KEY in CI) when local.properties lacks it.
fun localProp(name: String, env: String? = null): String =
    (localProps.getProperty(name) ?: env?.let { System.getenv(it) } ?: "")
        .trim().removeSurrounding("\"")

android {
    namespace = "com.jklinga.lolprofilewidget"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.jklinga.lolprofilewidget"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        buildConfigField("String", "RIOT_API_KEY", "\"${localProp("key", env = "RIOT_API_KEY")}\"")
        buildConfigField("String", "DEFAULT_PUUID", "\"${localProp("puuid")}\"")
    }

    buildTypes {
        release {
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    // App UI (normal Compose, used only by MainActivity)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    debugImplementation(libs.androidx.compose.ui.tooling)

    // Widget
    implementation(libs.glance.appwidget)
    implementation(libs.glance.material3)
    implementation(libs.work.runtime.ktx)
    implementation(libs.datastore.preferences)
}
