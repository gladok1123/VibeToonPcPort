plugins {
    kotlin("jvm")
    id("org.jetbrains.compose")
    id("org.jetbrains.kotlin.plugin.compose")
}

dependencies { implementation(compose.desktop.currentOs) }
kotlin { jvmToolchain(17) }
compose.desktop { application { mainClass = "com.vibetoon.desktop.MainKt" } }

tasks.withType<JavaExec>().configureEach {
    val nativeDir = rootProject.layout.projectDirectory.dir("out/native/Release").asFile
    systemProperty("vibetoon.native.dir", nativeDir.absolutePath)
    if (System.getProperty("os.name").startsWith("Windows")) {
        environment("PATH", "${nativeDir.absolutePath};${System.getenv("PATH") ?: ""}")
    }
}
