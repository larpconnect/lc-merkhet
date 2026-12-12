plugins {
    id("merkhet.java-library")
}

dependencies {
    api(libs.spring.context)
    testImplementation(libs.archunit.junit6)
    testImplementation(libs.assertj.core)
}
