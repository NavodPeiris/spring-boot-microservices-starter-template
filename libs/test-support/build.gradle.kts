plugins {
    id("petcare.library-conventions")
}

dependencies {
    api(platform(libs.spring.boot.bom))
    api("org.springframework.boot:spring-boot-testcontainers")
    api("org.testcontainers:testcontainers-postgresql")
    implementation("org.springframework.boot:spring-boot-starter-test")
}
