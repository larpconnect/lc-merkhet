plugins {
    id("merkhet.java-library")
}

dependencies {
    api(project(":domain"))
    api(project(":common"))
    api(libs.spring.context)
    implementation(libs.spring.boot.starter.jdbc)
    implementation(libs.spring.boot.starter.flyway)
    implementation(libs.flyway.database.postgresql)
    implementation(libs.slf4j.api)
    runtimeOnly(libs.postgresql)
    testImplementation(project(":test"))
    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
}
