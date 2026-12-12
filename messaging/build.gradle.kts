plugins {
    id("merkhet.java-library")
}

dependencies {
    api(project(":api"))
    api(project(":domain"))
    api(project(":common"))
    api(libs.spring.context)
    testImplementation(project(":test"))
    testImplementation(libs.assertj.core)
}
