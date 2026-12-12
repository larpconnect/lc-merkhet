plugins {
    id("merkhet.java-library")
}

dependencies {
    api(project(":common"))
    api(libs.spring.context)
    testImplementation(project(":test"))
    testImplementation(libs.assertj.core)
}
