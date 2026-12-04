plugins { kotlin("jvm") }

kotlin { jvmToolchain(17) }

dependencies { testImplementation(kotlin("test")) }

// Keep test discovery visible in Windows CI rather than relying on a non-NO-SOURCE task alone.
tasks.test {
    testLogging { events("passed", "skipped", "failed") }
}
