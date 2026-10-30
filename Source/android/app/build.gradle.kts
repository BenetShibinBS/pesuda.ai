plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
    namespace = "com.flowtype.app"
    compileSdk = 35
    defaultConfig { applicationId = "com.flowtype.app"; minSdk = 26; targetSdk = 35; versionCode = 14; versionName = "0.3.11"; manifestPlaceholders["cleartextAllowed"] = "false" }
    buildTypes { getByName("debug") { manifestPlaceholders["cleartextAllowed"] = "true" } }
    buildFeatures { buildConfig = true }
    testOptions { unitTests.isIncludeAndroidResources = true }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}

dependencies { testImplementation("org.robolectric:robolectric:4.14.1"); testImplementation("junit:junit:4.13.2"); testImplementation("org.json:json:20240303") }
