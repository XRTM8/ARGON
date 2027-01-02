import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.compose.multiplatform)
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    implementation(project(":shared-core"))
    implementation(project(":shared-ui"))

    implementation(compose.desktop.currentOs)
    implementation(compose.runtime)
    implementation(compose.foundation)
    implementation(compose.material3)
    implementation(compose.materialIconsExtended)
    implementation(compose.ui)

    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.swing)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(kotlin("test"))
    testImplementation(libs.kotlinx.coroutines.test)
}

compose.desktop {
    application {
        mainClass = "com.argon.desktop.MainKt"

        nativeDistributions {
            targetFormats(TargetFormat.Msi, TargetFormat.Exe)
            packageName = "ARGON"
            packageVersion = "4.0.2"
            description = "ARGON Download Manager & Flow LAN Transfer"
            vendor = "ARGON"
            includeAllModules = false
            modules("java.base", "java.desktop", "java.logging", "java.net.http", "jdk.crypto.ec", "jdk.httpserver")

            val nativeResourcesDir = project.file("appResources")
            if (nativeResourcesDir.exists()) {
                appResourcesRootDir.set(nativeResourcesDir)
            }

            windows {
                menuGroup = "ARGON"
                shortcut = true
                dirChooser = true
                perUserInstall = true
                upgradeUuid = "9d4c2a8e-6f1b-4c3d-a5e7-8b9f0c1d2e3f"
                val ico = project.rootProject.file("../src-tauri/icons/icon.ico")
                if (ico.exists()) {
                    iconFile.set(ico)
                }
            }
        }
    }
}
