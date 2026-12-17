import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.androidx.room)
}

room3 {
    schemaDirectory("$projectDir/schemas")
}

// Release signing key, kept out of Git: keystore.properties at the project root (storeFile, storePassword, keyAlias,
// keyPassword). Without it, release builds are signed with the debug key (local testing only).
val keystoreProperties: Properties? = rootProject.file("keystore.properties")
    .takeIf { it.exists() }
    ?.let { file -> Properties().apply { file.inputStream().use(::load) } }

// Versions come from Git, nothing to edit by hand: versionCode = number of commits (only ever grows), versionName =
// latest tag without its "v" (tag `v1.1` -> "1.1"; between two tags "1.1-3-gabc1234"). Falls back when Git or tags are missing.
fun git(vararg args: String): String? = runCatching {
    providers.exec {
        commandLine("git", *args)
        isIgnoreExitValue = true
    }.standardOutput.asText.get().trim().takeIf { it.isNotEmpty() }
}.getOrNull()

val gitVersionCode = git("rev-list", "--count", "HEAD")?.toIntOrNull() ?: 1
val gitVersionName = git("describe", "--tags", "--match", "v*")?.removePrefix("v") ?: "0.0.0-dev"

android {
    namespace = "com.sonson.zettaiexplorer"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "com.sonson.zettaiexplorer"
        minSdk = 34
        targetSdk = 37
        versionCode = gitVersionCode
        versionName = gitVersionName
    }

    signingConfigs {
        keystoreProperties?.let { props ->
            create("release") {
                storeFile = rootProject.file(props.getProperty("storeFile"))
                storePassword = props.getProperty("storePassword")
                keyAlias = props.getProperty("keyAlias")
                keyPassword = props.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            // A separate app (own data, own signature) so a dev build never replaces or erases the release installed
            // on the daily phone. Its name is overridden in src/debug/res.
            applicationIdSuffix = ".debug"
            // The launcher shortcuts name the package they open (a static shortcut cannot use a manifest placeholder).
            resValue("string", "shortcut_package", "com.sonson.zettaiexplorer.debug")
        }
        release {
            resValue("string", "shortcut_package", "com.sonson.zettaiexplorer")
            // R8: removes unused code and resources. Keep rules (if needed) go in proguard-rules.pro.
            optimization {
                enable = true
            }
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    packaging {
        // The list of dependencies each FTP library jar carries; three files under one name, none of them used.
        resources.excludes += "META-INF/DEPENDENCIES"
    }
    buildFeatures {
        compose = true
        resValues = true
    }
    lint {
        error += "NewApi"
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material.icons.core)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.ui.compose)
    implementation(libs.androidx.media3.transformer)
    implementation(libs.androidx.media3.session)
    implementation(libs.jaudiotagger.kt)
    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.navigation3.ui)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.sqlite.bundled)
    ksp(libs.androidx.room.compiler)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.webkit)
    implementation(libs.commonmark)
    implementation(libs.commons.compress)
    implementation(libs.xz)
    implementation(libs.ftpserver.core)
    constraints {
        implementation(libs.mina.core)
    }
    implementation(libs.commonmark.ext.tables)
    implementation(libs.commonmark.ext.strikethrough)
    implementation(libs.androidx.work.runtime)
    implementation(libs.coil.compose)
    implementation(libs.coil.gif)
    implementation(libs.coil.video)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    testImplementation(libs.junit)
    // Host tests run SQLite through the JVM build of the bundled driver (the Android build has no Windows library).
    testImplementation(libs.androidx.sqlite.bundled.jvm)
    testImplementation(libs.kotlinx.coroutines.test)
    debugImplementation(libs.androidx.compose.ui.tooling)
}

configurations.matching { it.name.startsWith("test") && it.name.endsWith("RuntimeClasspath") }.configureEach {
    exclude(group = "androidx.sqlite", module = "sqlite-bundled-android")
}
