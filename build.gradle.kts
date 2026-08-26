plugins {
    kotlin("jvm") version "2.4.20-RC2"
    id("com.gradleup.shadow") version "9.6.1"
}

val claimoApiVersion = "1.4.4-SNAPSHOT"
val hikariVersion = "7.1.0"

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
    maven("https://repo.vao.zone/releases")
    maven("https://repo.vao.zone/snapshots")
    maven("https://repo.extendedclip.com/releases/")
    mavenLocal()
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:1.21.11-R0.1-SNAPSHOT")
    compileOnly("zone.vao:claimo-api:$claimoApiVersion")
    compileOnly("com.zaxxer:HikariCP:$hikariVersion")
    compileOnly("com.google.code.gson:gson:2.14.0")
    compileOnly("me.clip:placeholderapi:2.12.3")
    compileOnly("io.github.miniplaceholders:miniplaceholders-api:3.1.0")
    implementation("org.jetbrains.kotlin:kotlin-stdlib-jdk8")
}

kotlin {
    jvmToolchain(21)
}

tasks {
    build {
        dependsOn(shadowJar)
    }

    jar {
        enabled = false
    }

    shadowJar {
        minimize()
        archiveFileName.set("ClaimoYouTubeAddon-v${project.version}.jar")
        dependencies {
            exclude(dependency("org.jetbrains.kotlin:.*:.*"))
        }
    }

    processResources {
        val props = mapOf(
            "version" to version,
            "hikariVersion" to hikariVersion,
        )
        filesMatching("plugin.yml") {
            expand(props)
        }
    }
}
