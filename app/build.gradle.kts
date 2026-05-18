plugins {
    id("com.android.application")
}

android {
    namespace = "local.hermes.wear"
    compileSdk = 36

    buildFeatures {
        buildConfig = true
    }

    defaultConfig {
        applicationId = "local.hermes.wear"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
        val defaultHermesUrl = providers.environmentVariable("HERMES_DEFAULT_URL").orElse("").get()
        val defaultHermesToken = providers.environmentVariable("HERMES_DEFAULT_TOKEN").orElse("").get()
        buildConfigField("String", "DEFAULT_HERMES_URL", "\"${defaultHermesUrl.replace("\\", "\\\\").replace("\"", "\\\"")}\"")
        buildConfigField("String", "DEFAULT_HERMES_TOKEN", "\"${defaultHermesToken.replace("\\", "\\\\").replace("\"", "\\\"")}\"")
        buildConfigField("String", "DEFAULT_HERMES_MODEL", "\"gpt-5.4\"")
    }
}
