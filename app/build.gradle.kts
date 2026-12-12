plugins {
    id("merkhet.spring-app")
}

dependencies {
    implementation(project(":api"))
    implementation(project(":common"))
    implementation(project(":domain"))
    implementation(project(":persistence"))
    implementation(project(":messaging"))
    implementation(libs.spring.context)
    implementation(libs.spring.boot.starter.webmvc)
    implementation(libs.spring.boot.starter.jdbc)
    implementation(libs.spring.boot.starter.flyway)
    implementation(libs.spring.boot.starter.actuator)
    implementation(libs.spring.boot.starter.validation)
    implementation(libs.logstash.logback.encoder)
    testImplementation(project(":test"))
    testImplementation(libs.spring.boot.starter.test)
    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
}
