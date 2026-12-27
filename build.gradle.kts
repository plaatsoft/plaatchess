plugins {
    java
    id("org.springframework.boot") version "4.1.3"
}

group = "nl.plaatsoft.chess"
version = "1.0.0"
description = "A browser chess game against a configurable computer opponent"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
}

repositories {
    mavenCentral()
    maven("https://jitpack.io")
}

dependencies {
    implementation(platform("org.springframework.boot:spring-boot-dependencies:4.2.1"))
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("org.springframework.boot:spring-boot-starter-thymeleaf")
    implementation("com.github.bhlangonijr:chesslib:1.3.7")
    testImplementation("org.springframework.boot:spring-boot-starter-test")
}

tasks.test {
    useJUnitPlatform()
}