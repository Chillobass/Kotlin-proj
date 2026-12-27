plugins {
    alias(libs.plugins.spring.boot)
}

dependencies {
    implementation(project(":common"))
    implementation(project(":users"))
    implementation(project(":tenders"))
    implementation(project(":bidding"))
    implementation(project(":contracts"))

    implementation(libs.grpc.netty)
    implementation(libs.spring.kafka)
    implementation(libs.coroutines.core)

    implementation(libs.spring.boot.starter.web)
    implementation(libs.spring.boot.starter.jdbc)
    implementation(libs.spring.boot.starter.validation)
    implementation(libs.spring.boot.starter.security)
    implementation(libs.spring.boot.starter.actuator)
    implementation(libs.jackson.kotlin)
    implementation(libs.kotlin.reflect)
    implementation(libs.flyway.core)
    implementation(libs.flyway.postgresql)
    implementation(libs.springdoc.openapi)
    runtimeOnly(libs.postgresql)

    testImplementation(testFixtures(project(":common")))
    testImplementation(libs.spring.boot.starter.test)
    testImplementation(libs.spring.boot.testcontainers)
    testImplementation(libs.spring.security.test)
    testImplementation(libs.testcontainers.postgresql)
    testImplementation(libs.testcontainers.junit.jupiter)
    testImplementation(libs.archunit.junit5)
}

tasks.bootJar {
    archiveFileName.set("tenderhub.jar")
}

tasks.jar {
    enabled = false
}
