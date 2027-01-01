import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

android {
    namespace = "com.app.mealflow"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.app.mealflow"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
        // 10.0.2.2 is the host machine as seen from the Android emulator. Use your LAN IP on a real device.
        // Default server address. Override at build time (-PapiBaseUrl=https://your-server/) or, without rebuilding, on the sign-in screen.
        // This is the backend that answers for this product today. The Wagbetna host named in the security review
        // (mealflow-improvements-mealflowbackend-mealflow.light-cloud.io) replied "This app is paused" with HTTP 503 to
        // every call, including /actuator/health, so a build that defaulted to it could not sign anyone in. Switch this
        // one line back once that host is running; -PapiBaseUrl overrides it without a code change.
        val apiBaseUrl = (project.findProperty("apiBaseUrl") as String?) ?: "https://lawazemna-api-lawazemna-dev.apps.rm2.thpm.p1.openshiftapps.com/"
        buildConfigField("String", "API_BASE_URL", "\"${apiBaseUrl.trimEnd('/')}/\"")

        // A test build is a flag on the build, not a branch to revert: -PtestBuild=true gives a separate app (its own
        // package, its own label, the server box and the one-tap accounts on the sign-in screen). A build without the
        // flag is the ordinary demo, untouched, so going back is one build and nothing to undo by hand.
        val testBuild = (project.findProperty("testBuild") as String?)?.toBoolean() ?: false
        buildConfigField("boolean", "TEST_BUILD", "$testBuild")
        // The ordinary build keeps the label it already had, in both languages; only the test build is renamed, so the
        // two can sit on the same phone without anyone guessing which one they are about to open.
        manifestPlaceholders["appLabel"] = if (testBuild) "كانتين تيست" else "@string/app_name"
        if (testBuild) {
            applicationIdSuffix = ".test"
            versionNameSuffix = "-test"
        }
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            isReturnDefaultValues = true
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    // A release build is what gets shared with people: shrunk, and signed with the debug key so it installs without
    // anyone having to hold a keystore. That is fine for a demo build; a store build needs a real signing key.
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.getByName("debug")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
}

// Push notifications need the google-services.json of your Firebase project in this folder (see README). Without it the app still
// builds and runs: notifications then appear inside the app instead of as phone alerts.
// The test build has its own package (…​.test), which the Firebase project does not know, so the plugin is left out there:
// the test app then shows its notifications inside the app, which is what a test build is for.
val isTestBuild = (project.findProperty("testBuild") as String?)?.toBoolean() ?: false
if (file("google-services.json").exists() && !isTestBuild) {
    apply(plugin = "com.google.gms.google-services")
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.compose.icons.extended)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.messaging)
    implementation(libs.coil.compose)
    implementation(libs.retrofit)
    implementation(libs.retrofit.kotlinx.serialization)
    implementation(libs.okhttp)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    implementation(libs.androidx.work.runtime)
    ksp(libs.androidx.room.compiler)
    implementation(libs.hilt.android)
    implementation(libs.osmdroid)
    testImplementation(libs.junit)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation("androidx.compose.ui:ui-test-junit4")
    testImplementation("androidx.test.ext:junit:1.3.0")
    testImplementation("org.robolectric:robolectric:4.18.1")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
    ksp(libs.hilt.compiler)
}

tasks.withType<Test>().configureEach {
    maxHeapSize = "800m"
    jvmArgs("-XX:MaxMetaspaceSize=384m", "-XX:+UseSerialGC")
}
