import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    kotlin("jvm")
    kotlin("plugin.compose")
    id("org.jetbrains.compose")
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(project(":shared"))
    implementation(compose.desktop.currentOs)
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.9.0")
    implementation("org.jetbrains.kotlinx:kotlinx-datetime:0.6.1")
    // Windows DPAPI（CryptProtectData / CryptUnprotectData）用于 entitlement 加密缓存
    implementation("net.java.dev.jna:jna-platform:5.14.0")
}

compose.desktop {
    application {
        mainClass = "com.shizhang.ledger.desktop.MainKt"
        jvmArgs += listOf("-Dfile.encoding=UTF-8")

        // 桌面端字节码保护：release 构建类型走 ProGuard（ProGuard 7.7.0 支持 Java 17/23 class 文件）。
        // 只做 shrink + 混淆（optimize=false，降低 Compose 运行期反射被激进优化破坏的风险）。
        // 产物：.\gradlew.bat :desktopApp:packageReleaseMsi → build\compose\binaries\main-release\msi\
        buildTypes.release.proguard {
            isEnabled.set(true)
            version.set("7.7.0")
            obfuscate.set(true)
            optimize.set(false)
            joinOutputJars.set(false)
            configurationFiles.from(file("proguard-desktop.pro"))
        }

        nativeDistributions {
            targetFormats(TargetFormat.Dmg, TargetFormat.Msi)
            packageName = "时账 TIME LEDGER"
            packageVersion = "1.0.0"
            description = "一天一张票，把时间当钱花。"
            vendor = "ShiZhang"
            copyright = "© 2026 ShiZhang"
            macOS {
                bundleID = "com.shizhang.ledger"
                dockName = "时账 TIME LEDGER"
                iconFile.set(project.file("icons/icon.icns"))
            }
            windows {
                menuGroup = "时账 TIME LEDGER"
                upgradeUuid = "0a7a5a4e-2f2c-4a37-9d6c-1f3a0b6c9e21"
                shortcut = true
                perUserInstall = true
                iconFile.set(project.file("icons/icon.ico"))
                dirChooser = true
            }
        }
    }
}

tasks.register<JavaExec>("vaultProbe") {
    group = "verification"
    description = "DesktopEntitlementVault（Windows DPAPI / 退路混淆信封）加解密往返探针"
    mainClass.set("com.shizhang.ledger.desktop.VaultProbeKt")
    classpath = sourceSets["main"].runtimeClasspath
    jvmArgs = listOf("-Dfile.encoding=UTF-8")
    args = listOf(project.findProperty("probeLicense")?.toString() ?: "")
}

tasks.register<JavaExec>("renderScreens") {
    group = "verification"
    description = "Render every screen of the real Compose UI to PNG files (offscreen, ImageComposeScene)."
    mainClass.set("com.shizhang.ledger.desktop.RenderScreensKt")
    classpath = sourceSets["main"].runtimeClasspath
    jvmArgs = listOf("-Dfile.encoding=UTF-8", "-Djava.awt.headless=true")
    args = listOf(
        project.findProperty("outDir")?.toString()
            ?: rootProject.file("screenshots/desktop").absolutePath,
        project.findProperty("scale")?.toString() ?: "2",
        project.findProperty("mode")?.toString() ?: "screens"
    )
}