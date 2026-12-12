import net.ltgt.gradle.errorprone.errorprone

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

tasks.named<JavaCompile>("compileTestJava") {
    options.errorprone.excludedPaths.set(
        ".*/build/generated/.*|.*/src/test/java/org/larpconnect/merkhet/test/fixtures/(generated|unmarked)/.*|.*/src/test/java/org/springframework/.*|.*/src/test/java/org/testcontainers/.*|.*/src/test/java/org/larpconnect/merkhet/RootPackageFixture\\.java",
    )
}
