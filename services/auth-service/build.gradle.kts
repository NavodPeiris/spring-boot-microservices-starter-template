plugins {
    id("petcare.postgres-conventions")
}

dependencies {
    implementation("org.springframework.boot:spring-boot-starter-jdbc")
    implementation("org.springframework.boot:spring-boot-starter-security-oauth2-authorization-server")
    // Login sessions live in Postgres so any replica can serve any request.
    implementation("org.springframework.boot:spring-boot-starter-session-jdbc")
    implementation("de.codecentric:spring-boot-admin-starter-client")
}
