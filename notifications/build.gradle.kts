plugins {
    alias(libs.plugins.spring.boot)
}

dependencies {
    implementation(project(":common"))
    implementation(project(":contracts"))
    implementation(libs.spring.boot.starter.jdbc)
    implementation(libs.grpc.netty)
    implementation(libs.spring.kafka)
    implementation(libs.flyway.core)
    implementation(libs.flyway.postgresql)
    runtimeOnly(libs.postgresql)

    testImplementation(testFixtures(project(":common")))
}

tasks.bootJar {
    archiveFileName.set("tenderhub-notifications.jar")
}
