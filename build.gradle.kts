plugins {
    kotlin("jvm") version "2.4.21"
    kotlin("plugin.spring") version "2.4.21"
    id("org.springframework.boot") version "4.2.1"
    id("io.spring.dependency-management") version "1.1.7"
}

group = "cubecrafter.app"
version = "0.0.1-SNAPSHOT"
description = "cube-crafter-api"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }
}

repositories {
    mavenCentral()
}

// Pins every dependency in gradle.lockfile, which security scanners read too.
// After changing one: ./gradlew dependencies --write-locks
dependencyLocking {
    lockAllConfigurations()
}

dependencies {
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("org.springframework.boot:spring-boot-starter-actuator")
    implementation("org.springdoc:springdoc-openapi-starter-webmvc-ui:3.3.0")
    implementation("org.jetbrains.kotlin:kotlin-reflect")
    implementation("tools.jackson.module:jackson-module-kotlin")
    implementation("org.worldcubeassociation.tnoodle:lib-scrambles:0.20.2") {
        // For calling TNoodle from JavaScript. Exportable.kt has the one type needed without it.
        exclude(group = "org.timepedia.exporter", module = "gwtexporter")
    }
    // The 4x4x4 solver lib-scrambles uses. Keep both at the same version.
    implementation("org.worldcubeassociation.tnoodle:scrambler-threephase:0.20.2")
    implementation("org.apache.xmlgraphics:batik-transcoder:1.20")
    // The transcoder finds its PNG encoder here at runtime.
    runtimeOnly("org.apache.xmlgraphics:batik-codec:1.20")
    testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
    testImplementation("org.jetbrains.kotlin:kotlin-test-junit5")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

kotlin {
    compilerOptions {
        freeCompilerArgs.addAll("-Xjsr305=strict")
    }
}

tasks.withType<Test> {
    useJUnitPlatform()
}
