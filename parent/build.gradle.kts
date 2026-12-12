plugins {
    id("merkhet.platform")
}

javaPlatform {
    allowDependencies()
}

dependencies {
    api(platform(libs.spring.boot.dependencies))
    api(platform(libs.junit.bom))
    api(platform(libs.testcontainers.bom))
    api(platform(libs.cucumber.bom))

    constraints {
        api(libs.spring.context)
        api(libs.spring.test)
        api(libs.spring.boot.starter.webmvc)
        api(libs.spring.boot.starter.jdbc)
        api(libs.spring.boot.starter.flyway)
        api(libs.spring.boot.starter.actuator)
        api(libs.spring.boot.starter.validation)
        api(libs.spring.boot.starter.test)
        api(libs.flyway.database.postgresql)
        api(libs.postgresql)
        api(libs.jakarta.validation.api)
        api(libs.jspecify)
        api(libs.archunit.junit6)
        api(libs.assertj.core)
        api(libs.mockito.core)
        api(libs.mockito.junit.jupiter)
        api(libs.testcontainers.postgresql)
        api(libs.cucumber.java)
        api(libs.cucumber.spring)
        api(libs.cucumber.junit.platform.engine)
        api(libs.junit.platform.suite)
        api(libs.mug)
        api(libs.mug.guava)
        api(libs.guava)
        api(libs.caffeine)
        api(libs.slf4j.api)
        api(libs.logback.classic)
        api(libs.logstash.logback.encoder)
        api(libs.commons.lang3)
        api(libs.errorprone.core)
        api(libs.nullaway)
        api(libs.spotbugs)
        api(libs.checkstyle)
        api(libs.google.java.format)
        api(libs.jacoco.core)
        api(libs.bcpkix.jdk18on)
    }
}
