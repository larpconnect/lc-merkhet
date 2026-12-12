plugins {
    id("merkhet.integration-test")
}

dependencies {
    testImplementation(project(":app"))
    testImplementation(project(":api"))
    testImplementation(project(":common"))
    testImplementation(project(":domain"))
    testImplementation(project(":messaging"))
    testImplementation(project(":persistence"))
    testImplementation(project(":test"))
    testImplementation(libs.spring.context)
    testImplementation(libs.spring.boot.starter.test)
    testImplementation(libs.spring.boot.starter.jdbc)
    testImplementation(libs.testcontainers.postgresql)
    testImplementation(libs.bcpkix.jdk18on)
    testImplementation(libs.cucumber.java)
    testImplementation(libs.cucumber.spring)
    testImplementation(libs.cucumber.junit.platform.engine)
    testImplementation(libs.junit.platform.suite)
    testImplementation(libs.assertj.core)
}
