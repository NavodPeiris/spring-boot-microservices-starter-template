// Every deployable under services/: web, health, metrics, tracing and a container image.
import org.springframework.boot.gradle.tasks.bundling.BootBuildImage
import org.springframework.boot.gradle.tasks.run.BootRun

plugins {
    id("petcare.java-conventions")
    id("org.springframework.boot")
}

dependencies {
    implementation(project(":libs:service-security"))
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("org.springframework.boot:spring-boot-starter-actuator")
    implementation("org.springframework.boot:spring-boot-starter-security")
    implementation("org.springframework.boot:spring-boot-starter-opentelemetry")
    runtimeOnly("io.micrometer:micrometer-registry-prometheus")

    testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
    testImplementation("org.springframework.boot:spring-boot-starter-security-test")
}

springBoot {
    // Without the timestamp the output is reproducible and can be cached.
    buildInfo { excludes = setOf("time") }
}

tasks.named<Jar>("jar") {
    enabled = false
}

tasks.named<BootRun>("bootRun") {
    environment("SPRING_PROFILES_ACTIVE", providers.environmentVariable("SPRING_PROFILES_ACTIVE").getOrElse("local"))
}

tasks.named<BootBuildImage>("bootBuildImage") {
    val registry = providers.gradleProperty("imageRegistry").getOrElse("petcare")
    val tag = providers.gradleProperty("imageTag").getOrElse("dev")
    imageName = "$registry/${project.name}:$tag"
    // Used only with --publishImage.
    docker {
        publishRegistry {
            username = providers.environmentVariable("REGISTRY_USERNAME")
            password = providers.environmentVariable("REGISTRY_PASSWORD")
        }
    }
}
