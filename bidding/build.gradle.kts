dependencies {
    api(project(":common"))
    implementation(project(":tenders"))
    implementation(project(":users"))

    implementation(libs.spring.boot.starter.web)
    implementation(libs.spring.boot.starter.jdbc)
    implementation(libs.spring.boot.starter.validation)
    implementation(libs.jackson.kotlin)
    implementation(libs.slf4j.api)

    testImplementation(testFixtures(project(":common")))
}
