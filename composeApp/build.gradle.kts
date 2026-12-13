import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties
import org.jetbrains.compose.ExperimentalComposeLibrary
import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.kotlinSerialization)
    alias(libs.plugins.googleServices)
    alias(libs.plugins.firebaseCrashlytics)
}

kotlin {
    androidTarget {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_11)
        }
    }

    jvm("desktop")
    
    listOf(
        iosArm64(),
        iosSimulatorArm64()
    ).forEach { iosTarget ->
        iosTarget.binaries.framework {
            baseName = "ComposeApp"
            isStatic = true
        }
    }
    
    sourceSets {
        androidMain.dependencies {
            implementation(compose.preview)
            implementation(libs.androidx.activity.compose)
            implementation(libs.ktor.client.android)
            implementation(libs.webview.multiplatform)
            implementation(libs.androidx.fragment)
        }

        iosMain.dependencies {
            implementation(libs.ktor.client.darwin)
            implementation(libs.webview.multiplatform)
        }

        val desktopMain by getting {
            dependencies {
                implementation(compose.desktop.currentOs)
                implementation(libs.ktor.client.cio)

                // JavaFX WebView for Mermaid rendering (sandbox-safe, uses native WebKit)
                val os = System.getProperty("os.name").lowercase()
                val arch = System.getProperty("os.arch").lowercase()
                val javafxPlatform = when {
                    os.contains("mac") && arch.contains("aarch64") -> "mac-aarch64"
                    os.contains("mac") -> "mac"
                    os.contains("win") -> "win"
                    else -> "linux"
                }
                val javafxVersion = libs.versions.javafx.get()
                listOf("javafx-base", "javafx-graphics", "javafx-controls", "javafx-web", "javafx-swing").forEach {
                    implementation("org.openjfx:$it:$javafxVersion:$javafxPlatform")
                }
            }
        }

        commonMain.dependencies {
            implementation(compose.runtime)
            implementation(compose.foundation)
            implementation(compose.material3)
            implementation(compose.materialIconsExtended)
            implementation(compose.ui)
            implementation(compose.components.resources)
            implementation(compose.components.uiToolingPreview)
            implementation(libs.androidx.lifecycle.viewmodelCompose)
            implementation(libs.androidx.lifecycle.runtimeCompose)

            // Markdown rendering
            implementation(libs.markdown.renderer)
            implementation(libs.markdown.renderer.m3)
            implementation(libs.markdown.renderer.code)
            implementation(libs.markdown.renderer.coil3)

            // HTTP client
            implementation(libs.ktor.client.core)
            implementation(libs.ktor.client.content.negotiation)

            // File picker
            implementation(libs.filekit.dialogs.compose)

            // Image loading
            implementation(libs.coil.compose)
            implementation(libs.coil.network.ktor)

            // Serialization
            implementation(libs.kotlinx.serialization.json)

            // Coroutines
            implementation(libs.kotlinx.coroutines.core)
        }

        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.ktor.client.mock)
        }

        // Compose UI tests run on desktop (JVM). Android would need Robolectric or an
        // instrumented source set, so they are not in commonTest yet.
        val desktopTest by getting {
            dependencies {
                @OptIn(ExperimentalComposeLibrary::class)
                implementation(compose.uiTest)
            }
        }
    }
}

val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.exists()) {
        load(keystorePropertiesFile.inputStream())
    }
}

val notarizationPropertiesFile = rootProject.file("notarization.properties")
val notarizationProperties = Properties().apply {
    if (notarizationPropertiesFile.exists()) {
        load(notarizationPropertiesFile.inputStream())
    }
}

// Load version properties
val versionPropertiesFile = rootProject.file("version.properties")
val versionProperties = Properties().apply {
    if (versionPropertiesFile.exists()) {
        load(versionPropertiesFile.inputStream())
    }
}

val ciVersionCode = project.findProperty("versionCode")?.toString()?.toIntOrNull()
val ciVersionName = project.findProperty("versionName")?.toString()

val appVersionCode = ciVersionCode ?: versionProperties.getProperty("versionCode", "6").toInt()
val appVersionName = ciVersionName ?: versionProperties.getProperty("versionName", "1.0")

android {
    namespace = "com.markduenas.markdownviewer"
    compileSdk = libs.versions.android.compileSdk.get().toInt()

    buildFeatures {
        buildConfig = true
    }

    defaultConfig {
        applicationId = "com.markduenas.markdownviewer"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = appVersionCode
        versionName = appVersionName
    }

    signingConfigs {
        // keystore.properties is not in the repo. Without it (a clean checkout or CI)
        // there is no release signing config, and debug builds and unit tests still run.
        if (keystorePropertiesFile.exists()) {
            create("release") {
                storeFile = file(keystoreProperties["storeFile"] as String)
                storePassword = keystoreProperties["storePassword"] as String
                keyAlias = keystoreProperties["keyAlias"] as String
                keyPassword = keystoreProperties["keyPassword"] as String
            }
        }
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
    buildTypes {
        getByName("release") {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = signingConfigs.findByName("release")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    debugImplementation(compose.uiTooling)

    // Firebase (Android only)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.analytics)
    implementation(libs.firebase.crashlytics)
}

// Pass -PmacAppStore=true to build for Mac App Store instead of direct distribution
val macAppStore = project.findProperty("macAppStore")?.toString()?.toBoolean() ?: false

compose.desktop {
    application {
        mainClass = "com.markduenas.markdownviewer.MainKt"
        nativeDistributions {
            targetFormats(TargetFormat.Dmg, TargetFormat.Pkg)
            packageName = "MarkdownViewer"
            packageVersion = "1.0.1"
            macOS {
                bundleID = "com.markduenas.markdownviewer"
                iconFile.set(project.file("MarkdownViewer.icns"))
                appCategory = "public.app-category.developer-tools"
                minimumSystemVersion = "12.0"
                dmgPackageVersion = "1.0.1"
                pkgPackageVersion = "1.0.1"
                entitlementsFile.set(project.file("entitlements.mac.plist"))
                runtimeEntitlementsFile.set(project.file("entitlements.mac.runtime.plist"))
                if (macAppStore) {
                    // Mac App Store: use distribution certificate
                    signing {
                        sign.set(true)
                        identity.set("3rd Party Mac Developer Application: Mark Duenas (A8AAE5A4T6)")
                    }
                    // jpackage must embed the profile with the canonical filename for codesign to accept it.
                    val legacyProfileFile = project.file("macos_distribution.provisionprofile")
                    val alternateProfileFile = project.file("macOS_distribution_for_markdown_viewer.provisionprofile")
                    val sourceProfileFile = when {
                        legacyProfileFile.exists() -> legacyProfileFile
                        alternateProfileFile.exists() -> alternateProfileFile
                        else -> null
                    }
                    if (sourceProfileFile != null) {
                        val embeddedProfileFile = layout.buildDirectory.file(
                            "compose/profiles/embedded.provisionprofile"
                        ).get().asFile
                        embeddedProfileFile.parentFile.mkdirs()
                        sourceProfileFile.copyTo(embeddedProfileFile, overwrite = true)
                        provisioningProfile.set(embeddedProfileFile)
                    }
                } else {
                    // Direct distribution: Developer ID signed + notarized DMG
                    signing {
                        sign.set(true)
                        identity.set("Developer ID Application: Mark Duenas (A8AAE5A4T6)")
                    }
                }
            }
        }
    }
}

// Notarize and staple the DMG using the stored keychain profile
tasks.register("notarizeAndStapleDmg") {
    dependsOn(":composeApp:packageDmg")
    val keychainProfile = notarizationProperties["keychainProfile"] as? String ?: "notarytool-profile"
    doLast {
        val dmgDir = layout.buildDirectory.dir("compose/binaries/main/dmg").get().asFile
        val dmg = dmgDir.listFiles()?.firstOrNull { it.extension == "dmg" }
            ?: error("No DMG found in $dmgDir")

        println("Submitting ${dmg.name} for notarization...")
        exec {
            commandLine(
                "xcrun", "notarytool", "submit", "--wait",
                "--keychain-profile", keychainProfile,
                dmg.absolutePath
            )
        }

        println("Stapling notarization ticket to ${dmg.name}...")
        exec {
            commandLine("xcrun", "stapler", "staple", dmg.absolutePath)
        }

        println("Done! Signed and notarized DMG: ${dmg.absolutePath}")
    }
}

// Sign the .pkg with the Mac Installer cert, then submit to App Store Connect
// Usage: ./gradlew -PmacAppStore=true packagePkg appStoreRelease
tasks.register("appStoreRelease") {
    dependsOn(":composeApp:packagePkg")
    val appleId = notarizationProperties["appleId"] as? String ?: ""
    val keychainProfile = notarizationProperties["keychainProfile"] as? String ?: "notarytool-profile"
    doLast {
        if (!macAppStore) error("Run with -PmacAppStore=true")

        val pkgDir = layout.buildDirectory.dir("compose/binaries/main/pkg").get().asFile
        val unsignedPkg = pkgDir.listFiles()?.firstOrNull { it.extension == "pkg" }
            ?: error("No PKG found in $pkgDir")

        val signedPkg = File(pkgDir, unsignedPkg.nameWithoutExtension + "-signed.pkg")

        println("Re-signing ${unsignedPkg.name} with Mac Installer certificate...")
        exec {
            commandLine(
                "productsign",
                "--sign", "3rd Party Mac Developer Installer: Mark Duenas (A8AAE5A4T6)",
                unsignedPkg.absolutePath,
                signedPkg.absolutePath
            )
        }

        println("Validating package signature...")
        exec {
            commandLine("pkgutil", "--check-signature", signedPkg.absolutePath)
        }

        println("Uploading ${signedPkg.name} to App Store Connect...")
        exec {
            commandLine(
                "xcrun", "altool", "--upload-package", signedPkg.absolutePath,
                "--type", "macos",
                "--apiKey", "", // Use --apple-id + --password if no API key
                "--apple-id", appleId,
                "--password", "@keychain:notarytool-profile",
                "--asc-provider", "A8AAE5A4T6"
            )
        }

        println("Done! Package submitted to App Store Connect.")
    }
}
