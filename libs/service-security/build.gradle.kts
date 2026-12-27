plugins {
    id("petcare.library-conventions")
}

dependencies {
    // compileOnly: each service decides which of these it needs, and the auto-configuration adapts.
    compileOnly("org.springframework.boot:spring-boot-starter-webmvc")
    compileOnly("org.springframework.boot:spring-boot-starter-actuator")
    compileOnly("org.springframework.boot:spring-boot-starter-security")
    compileOnly("org.springframework.boot:spring-boot-starter-security-oauth2-resource-server")
}
