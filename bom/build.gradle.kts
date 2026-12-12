plugins {
    id("merkhet.platform")
}

dependencies {
    constraints {
        api(project(":api"))
        api(project(":common"))
        api(project(":domain"))
        api(project(":persistence"))
        api(project(":messaging"))
        api(project(":app"))
        api(project(":test"))
    }
}
