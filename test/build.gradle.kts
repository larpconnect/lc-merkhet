plugins {
    id("merkhet.java-library")
}

dependencies {
    api(project(":common"))
    api(libs.archunit.junit6)
    api(libs.junit.jupiter.api)
    api(libs.assertj.core)
    implementation(libs.spring.context)
}
