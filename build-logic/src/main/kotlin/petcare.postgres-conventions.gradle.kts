// Added by services that own a PostgreSQL database: migrations, driver and Testcontainers support.
plugins {
    id("petcare.service-conventions")
}

dependencies {
    implementation("org.springframework.boot:spring-boot-starter-flyway")
    runtimeOnly("org.flywaydb:flyway-database-postgresql")
    runtimeOnly("org.postgresql:postgresql")

    "integrationTestImplementation"(project(":libs:test-support"))
}
