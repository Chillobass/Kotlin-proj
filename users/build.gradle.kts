dependencies {
    api(project(":common"))

    implementation(libs.spring.boot.starter.web)
    implementation(libs.spring.boot.starter.jdbc)
    implementation(libs.spring.boot.starter.validation)
    implementation(libs.spring.security.crypto)
    implementation(libs.jackson.kotlin)
    implementation(libs.slf4j.api)

    testImplementation(testFixtures(project(":common")))
}
