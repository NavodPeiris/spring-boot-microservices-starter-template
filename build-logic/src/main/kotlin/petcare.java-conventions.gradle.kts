// Applied to every module: toolchain, BOMs, formatting and the two test suites.
plugins {
    java
    id("com.diffplug.spotless")
}

val libs = versionCatalogs.named("libs")

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(libs.findVersion("java").get().requiredVersion)
    }
}

dependencies {
    val boms = listOf("spring-boot-bom", "spring-ai-bom", "spring-boot-admin-bom")
        .map { platform(libs.findLibrary(it).get()) }
    boms.forEach {
        implementation(it)
        annotationProcessor(it)
    }
    annotationProcessor("org.springframework.boot:spring-boot-configuration-processor")
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.compilerArgs.addAll(listOf("-parameters", "-Xlint:all,-processing,-serial,-classfile"))
}

testing {
    suites {
        // Fast tests, no Docker needed.
        named<JvmTestSuite>("test") {
            useJUnitJupiter()
        }
        // Tests that run against real infrastructure through Testcontainers.
        register<JvmTestSuite>("integrationTest") {
            useJUnitJupiter()
            targets.configureEach {
                testTask.configure { shouldRunAfter(tasks.named("test")) }
            }
        }
    }
}

configurations {
    named("integrationTestImplementation") { extendsFrom(testImplementation.get()) }
    named("integrationTestRuntimeOnly") { extendsFrom(testRuntimeOnly.get()) }
}

dependencies {
    // Class directories, not the module's jar: services do not build a plain jar.
    "integrationTestImplementation"(sourceSets.main.get().output)
}

tasks.named("check") {
    dependsOn(testing.suites.named("integrationTest"))
}

tasks.withType<Test>().configureEach {
    // Tests must not reach out to other running services.
    environment("SPRING_PROFILES_ACTIVE", "local")
    systemProperty("spring.boot.admin.client.enabled", "false")
}

spotless {
    java {
        googleJavaFormat()
        removeUnusedImports()
    }
}
