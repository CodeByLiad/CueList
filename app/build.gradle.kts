import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// local.properties is git-ignored and holds everything this machine knows that the repository
// must not. An APK is a zip anyone can open, so what goes into a release build is decided one
// value at a time, below, rather than by habit. Nothing here has a default beyond empty.
val localProps = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}
fun local(key: String): String = localProps.getProperty(key, "")

android {
    namespace = "com.jinatra.cuelist"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.jinatra.cuelist"
        minSdk = 26
        targetSdk = 35
        versionCode = 26
        versionName = "0.6.3"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField("String", "TMDB_API_KEY", "\"\"")
        buildConfigField("String", "SUPABASE_URL", "\"\"")
        buildConfigField("String", "SUPABASE_PUBLISHABLE_KEY", "\"\"")
    }

    // Signing is set up only when this machine has the keystore. Without it the release build
    // is simply unsigned rather than failing, so anyone can still clone the repository and
    // build it — which is the point of shipping the source.
    signingConfigs {
        val storePath = local("release.storeFile")
        val store = storePath.takeIf { it.isNotBlank() }?.let { rootProject.file(it) }
        if (store != null && store.exists()) {
            create("release") {
                storeFile = store
                storePassword = local("release.storePassword")
                keyAlias = local("release.keyAlias")
                keyPassword = local("release.keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            buildConfigField("String", "TMDB_API_KEY", "\"${local("tmdb.apiKey")}\"")
            buildConfigField("String", "SUPABASE_URL", "\"${local("supabase.url")}\"")
            buildConfigField("String", "SUPABASE_PUBLISHABLE_KEY", "\"${local("supabase.publishableKey")}\"")
        }
        release {
            // Supabase's publishable key is built to sit in client apps: on its own it can
            // read and write nothing, because every policy on the table is written against
            // the signed-in user and Row Level Security stands behind it. Withholding it
            // would break backup and protect nothing, so it ships.
            buildConfigField("String", "SUPABASE_URL", "\"${local("supabase.url")}\"")
            buildConfigField(
                "String",
                "SUPABASE_PUBLISHABLE_KEY",
                "\"${local("supabase.publishableKey")}\"",
            )

            // The TMDB key is not that kind of key. It is one shared secret carrying one
            // quota, and anyone who unzips the APK has it. So it goes in only when this
            // machine says so, which is reasonable for a private build going onto one
            // phone and is wrong for anything published. Leave the flag out of
            // local.properties and the release simply has no film search; the app says so
            // where it would have searched.
            if (local("release.embedTmdbKey") == "true") {
                buildConfigField("String", "TMDB_API_KEY", "\"${local("tmdb.apiKey")}\"")
            }

            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    dependenciesInfo {
        // F-Droid and IzzyOnDroid reject the encrypted dependency blob.
        includeInApk = false
        includeInBundle = false
    }
    packaging {
        resources.excludes += setOf("/META-INF/{AL2.0,LGPL2.1}")
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.androidx.datastore.preferences)
    debugImplementation(libs.androidx.ui.tooling)
    testImplementation(libs.junit)
}
