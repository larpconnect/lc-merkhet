plugins {
    java
    id("merkhet.java-conventions")
    id("org.springframework.boot")
}

tasks.named<Jar>("jar") {
    enabled = true
}
