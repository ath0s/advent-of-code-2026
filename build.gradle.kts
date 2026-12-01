import org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_25
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

plugins {
    kotlin("jvm") version "2.4.21"
}

repositories {
    mavenCentral()
}

dependencies {
    implementation(kotlin("reflect"))
    implementation("org.jetbrains:annotations:26.1.0")

    testImplementation(platform("org.junit:junit-bom:6.1.3"))
    testImplementation("org.junit.jupiter:junit-jupiter-params")
    testImplementation(kotlin("test"))

    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

kotlin {
    compilerOptions {
        jvmTarget = JVM_25
        freeCompilerArgs.add("-Xname-based-destructuring=complete")
    }
}

tasks {

    wrapper {
        gradleVersion = "9.9.3"
    }

    withType<JavaCompile> {
        enabled = false
        options.release = 25
    }

    test {
        useJUnitPlatform()
    }

}
