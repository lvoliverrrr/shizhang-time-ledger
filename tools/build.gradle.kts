import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    kotlin("jvm")
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(project(":shared"))
}

fun toolArgs(): List<String> =
    (project.findProperty("args")?.toString() ?: "").split(" ").filter { it.isNotBlank() }

tasks.register<JavaExec>("licenseKeygen") {
    group = "tools"
    description = "离线许可码工具：keygen / issue / verify / inspect（读 SHIZHANG_LICENSE_PRIVATE_KEY 或 --key）"
    mainClass.set("com.shizhang.ledger.tools.LicenseKeygenKt")
    classpath = sourceSets["main"].runtimeClasspath
    workingDir = rootProject.projectDir
    args = toolArgs()
}

tasks.register<JavaExec>("license-keygen") {
    group = "tools"
    description = "licenseKeygen 的别名（与交接稿中的 :tools:license-keygen 一致）"
    mainClass.set("com.shizhang.ledger.tools.LicenseKeygenKt")
    classpath = sourceSets["main"].runtimeClasspath
    workingDir = rootProject.projectDir
    args = toolArgs()
}