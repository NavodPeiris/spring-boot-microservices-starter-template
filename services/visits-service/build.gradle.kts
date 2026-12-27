plugins {
    id("petcare.postgres-conventions")
}

dependencies {
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("org.springframework.boot:spring-boot-starter-security-oauth2-resource-server")
    implementation("de.codecentric:spring-boot-admin-starter-client")
    implementation(libs.springdoc.webmvc.ui)
}
