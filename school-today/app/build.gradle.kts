import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

// Секрети підпису не тримаємо в git: читаємо keystore.properties (файл
// у .gitignore) або змінні середовища. Без них release збереться непідписаним.
val keystoreProperties = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

fun signingValue(key: String, env: String): String? =
    keystoreProperties.getProperty(key)?.takeIf { it.isNotBlank() }
        ?: System.getenv(env)?.takeIf { it.isNotBlank() }

val releaseStoreFile = signingValue("storeFile", "SCHOOLTODAY_STORE_FILE")
val releaseStorePassword = signingValue("storePassword", "SCHOOLTODAY_STORE_PASSWORD")
val releaseKeyAlias = signingValue("keyAlias", "SCHOOLTODAY_KEY_ALIAS")
val releaseKeyPassword = signingValue("keyPassword", "SCHOOLTODAY_KEY_PASSWORD")
val hasReleaseSigning = releaseStoreFile != null &&
    releaseStorePassword != null &&
    releaseKeyAlias != null &&
    releaseKeyPassword != null

// Версія береться з APP_VERSION (CI передає git-тег) або з найближчого
// git-тегу. Хардкод у build-файлі прибрано, щоб реліз і APK завжди збігалися
// з тегом. versionCode = major * 10000 + minor * 100 + patch.
val semanticVersion = Regex("""^\d+\.\d+\.\d+(?:[-+].*)?$""")

fun gitDescribeTag(): String? = runCatching {
    val process = ProcessBuilder("git", "describe", "--tags", "--abbrev=0", "--match", "v*")
        .directory(rootProject.projectDir)
        .redirectErrorStream(true)
        .start()
    val output = process.inputStream.bufferedReader().use { it.readText().trim() }
    if (process.waitFor() == 0) output else null
}.getOrNull()

val resolvedVersionName: String = sequenceOf(
    System.getenv("APP_VERSION"),
    gitDescribeTag(),
)
    .filterNotNull()
    .map { it.trim().removePrefix("v") }
    .firstOrNull { semanticVersion.matches(it) }
    ?: "0.0.0"

val resolvedVersionCode: Int = Regex("""^(\d+)\.(\d+)\.(\d+)""")
    .find(resolvedVersionName)
    ?.destructured
    ?.let { (major, minor, patch) ->
        major.toInt() * 10_000 + minor.toInt() * 100 + patch.toInt()
    }
    ?: 1

android {
    namespace = "com.schooltoday.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.schooltoday.app"
        minSdk = 26
        targetSdk = 35
        versionCode = resolvedVersionCode
        versionName = resolvedVersionName

        // UI завжди українською, незалежно від мови системи
        resourceConfigurations += listOf("uk")
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = file(releaseStoreFile!!)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    // Compose Compiler підключається плагіном `org.jetbrains.kotlin.plugin.compose`;
    // окремий `kotlinCompilerExtensionVersion` під Kotlin 2.x не використовується.

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.okhttp)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)

    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
}
