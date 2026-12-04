plugins {
    kotlin("jvm")
    id("org.jetbrains.compose")
    id("org.jetbrains.kotlin.plugin.compose")
}

dependencies {
    implementation(compose.desktop.currentOs)
    testImplementation(kotlin("test"))
}
kotlin { jvmToolchain(17) }
compose.desktop { application { mainClass = "com.vibetoon.desktop.MainKt" } }

tasks.withType<JavaExec>().configureEach {
    val nativeDir = rootProject.layout.projectDirectory.dir("out/native/Release").asFile
    systemProperty("vibetoon.native.dir", nativeDir.absolutePath)
    if (System.getProperty("os.name").startsWith("Windows")) {
        environment("PATH", "${nativeDir.absolutePath};${System.getenv("PATH") ?: ""}")
    }
}

// Automated process smoke; no claim of visual or physical-DPI verification.
listOf("triangle", "renderer").forEach { mode ->
    tasks.register<JavaExec>("${mode}ComposeSmoke") {
        dependsOn(tasks.named("classes"))
        classpath = sourceSets.main.get().runtimeClasspath
        mainClass.set("com.vibetoon.desktop.MainKt")
        args("--${mode}-smoke")
    }
}

// Native integration tests use the same local DLL search path as desktop:run.
tasks.withType<Test>().configureEach {
    val nativeDir = rootProject.layout.projectDirectory.dir("out/native/Release").asFile
    systemProperty("vibetoon.native.dir", nativeDir.absolutePath)
    systemProperty("vibetoon.fixture.dir", rootProject.layout.projectDirectory.dir("fixtures/psd").asFile.absolutePath)
    if (System.getProperty("os.name").startsWith("Windows")) {
        environment("PATH", "${nativeDir.absolutePath};${System.getenv("PATH") ?: ""}")
    }
}
