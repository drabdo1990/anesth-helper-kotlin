import java.io.File
import java.security.KeyStore
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.example"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.aistudio.anesthassist.krmvqt"
        minSdk = 26
        targetSdk = 36
        versionCode = 2
        versionName = "2.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    signingConfigs {
        create("release") {
            val loadedProps = Properties().apply {
                listOf(
                    rootProject.file("keystore.properties"),
                    rootProject.file("key.properties"),
                    rootProject.file("signing.properties"),
                    rootProject.file("release.properties"),
                    file("keystore.properties"),
                    file("key.properties"),
                    file("signing.properties"),
                ).filter { it.exists() }.forEach { propFile ->
                    propFile.inputStream().use { load(it) }
                }
            }

            val allInputs = linkedMapOf<String, String>()
            project.properties.forEach { (k, v) ->
                val str = v?.toString()?.trim()
                if (!str.isNullOrEmpty()) allInputs[k] = str
            }
            System.getenv().forEach { (k, v) ->
                val str = v?.trim()
                if (!str.isNullOrEmpty() && k !in allInputs) allInputs[k] = str
            }
            System.getProperties().forEach { (k, v) ->
                val key = k?.toString()
                val str = v?.toString()?.trim()
                if (!key.isNullOrEmpty() && !str.isNullOrEmpty() && key !in allInputs) allInputs[key] = str
            }
            loadedProps.stringPropertyNames().forEach { k ->
                val str = loadedProps.getProperty(k)?.trim()
                if (!str.isNullOrEmpty() && k !in allInputs) allInputs[k] = str
            }

            fun resolveExplicit(keys: List<String>): String? =
                keys.firstNotNullOfOrNull { key -> allInputs[key] }

            fun resolveDynamic(predicate: (String) -> Boolean): String? =
                allInputs.entries.firstOrNull { (k, _) ->
                    val norm = k.lowercase().replace(Regex("[^a-z0-9]"), "")
                    !norm.contains("debug") && predicate(norm)
                }?.value

            fun resolveExistingFile(rawPath: String?): File? {
                if (rawPath.isNullOrBlank()) return null
                return listOf(
                    File(rawPath),
                    rootProject.file(rawPath),
                    file(rawPath),
                ).firstOrNull { it.exists() && it.isFile && it.name != "debug.keystore" }
            }

            val explicitStorePath = resolveExplicit(
                listOf(
                    "android.injected.signing.store.file",
                    "RELEASE_STORE_FILE",
                    "RELEASE_KEYSTORE_PATH",
                    "RELEASE_KEYSTORE_FILE",
                    "KEYSTORE_PATH",
                    "KEYSTORE_FILE",
                    "KEY_STORE_PATH",
                    "KEY_STORE_FILE",
                    "UPLOAD_STORE_FILE",
                    "UPLOAD_KEYSTORE_PATH",
                    "UPLOAD_KEYSTORE_FILE",
                    "ANDROID_KEYSTORE_PATH",
                    "ANDROID_KEYSTORE_FILE",
                    "SIGNING_STORE_FILE",
                    "SIGNING_KEYSTORE_PATH",
                    "SIGNING_KEYSTORE_FILE",
                    "STORE_FILE",
                    "STORE_PATH",
                    "releaseStoreFile",
                    "keystorePath",
                    "keystoreFile",
                    "storeFile",
                )
            ) ?: resolveDynamic { norm ->
                (norm.contains("keystore") || norm.contains("storefile") || norm.contains("storepath")) &&
                    !norm.contains("pass") &&
                    !norm.contains("alias") &&
                    !norm.contains("base64") &&
                    !norm.contains("b64")
            }

            val resolvedStoreFile = resolveExistingFile(explicitStorePath)
                ?: listOf(
                    rootProject.file("release.keystore"),
                    rootProject.file("upload.keystore"),
                    rootProject.file("release.jks"),
                    rootProject.file("upload.jks"),
                    rootProject.file("keystore.jks"),
                    file("release.keystore"),
                    file("upload.keystore"),
                ).firstOrNull { it.exists() && it.isFile }
                ?: rootDir.listFiles()
                    ?.firstOrNull {
                        it.isFile &&
                            (it.name.endsWith(".keystore") || it.name.endsWith(".jks")) &&
                            it.name != "debug.keystore"
                    }

            val resolvedStorePassword = resolveExplicit(
                listOf(
                    "android.injected.signing.store.password",
                    "RELEASE_STORE_PASSWORD",
                    "RELEASE_KEYSTORE_PASSWORD",
                    "KEYSTORE_PASSWORD",
                    "KEY_STORE_PASSWORD",
                    "UPLOAD_STORE_PASSWORD",
                    "UPLOAD_KEYSTORE_PASSWORD",
                    "ANDROID_KEYSTORE_PASSWORD",
                    "SIGNING_STORE_PASSWORD",
                    "SIGNING_KEYSTORE_PASSWORD",
                    "STORE_PASSWORD",
                    "KEYSTORE_PASS",
                    "STORE_PASS",
                    "releaseStorePassword",
                    "keystorePassword",
                    "storePassword",
                )
            ) ?: resolveDynamic { norm ->
                norm.contains("storepass") || norm.contains("keystorepass")
            }

            val resolvedKeyPassword = resolveExplicit(
                listOf(
                    "android.injected.signing.key.password",
                    "RELEASE_KEY_PASSWORD",
                    "KEY_PASSWORD",
                    "UPLOAD_KEY_PASSWORD",
                    "ANDROID_KEY_PASSWORD",
                    "SIGNING_KEY_PASSWORD",
                    "KEY_PASS",
                    "releaseKeyPassword",
                    "keyPassword",
                )
            ) ?: resolveDynamic { norm ->
                norm.contains("keypass") && !norm.contains("storepass") && !norm.contains("keystorepass")
            } ?: resolvedStorePassword

            val resolvedKeyAlias = resolveExplicit(
                listOf(
                    "android.injected.signing.key.alias",
                    "RELEASE_KEY_ALIAS",
                    "KEY_ALIAS",
                    "KEYSTORE_ALIAS",
                    "UPLOAD_KEY_ALIAS",
                    "ANDROID_KEY_ALIAS",
                    "SIGNING_KEY_ALIAS",
                    "RELEASE_ALIAS",
                    "ALIAS",
                    "releaseKeyAlias",
                    "keyAlias",
                )
            ) ?: resolveDynamic { norm ->
                norm.contains("alias")
            } ?: run {
                if (resolvedStoreFile != null && resolvedStorePassword != null) {
                    runCatching {
                        val ks = KeyStore.getInstance(resolvedStoreFile, resolvedStorePassword.toCharArray())
                        ks.aliases().toList().firstOrNull { !it.equals("androiddebugkey", ignoreCase = true) }
                    }.getOrNull()
                } else {
                    null
                }
            }

            if (resolvedStoreFile != null &&
                resolvedStorePassword != null &&
                resolvedKeyAlias != null &&
                resolvedKeyPassword != null
            ) {
                storeFile = resolvedStoreFile
                storePassword = resolvedStorePassword
                keyAlias = resolvedKeyAlias
                keyPassword = resolvedKeyPassword
            }
        }
        create("debugConfig") {
            storeFile = file("${rootDir}/debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            val releaseSigning = signingConfigs.getByName("release")
            if (releaseSigning.storeFile != null &&
                releaseSigning.storePassword != null &&
                releaseSigning.keyAlias != null &&
                releaseSigning.keyPassword != null
            ) {
                signingConfig = releaseSigning
            }
        }
        debug {
            signingConfig = signingConfigs.getByName("debugConfig")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    // implementation(libs.androidx.compose.material3.window.size)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.junit)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
