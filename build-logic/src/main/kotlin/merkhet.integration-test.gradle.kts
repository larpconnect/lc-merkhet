plugins {
    java
    id("merkhet.java-conventions")
}

tasks.named("jacocoTestReport") {
    enabled = false
}

tasks.named("jacocoTestCoverageVerification") {
    enabled = false
}
