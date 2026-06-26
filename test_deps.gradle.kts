repositories {
    mavenCentral()
}
configurations.create("testDeps")
dependencies {
    "testDeps"("dev.snipme:highlights:0.9.0")
}
