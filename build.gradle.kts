plugins {
    kotlin("jvm") version "2.4.20-Beta1"
    id("com.gradleup.shadow") version "9.4.3"
}

val claimoApiVersion = "1.0-SNAPSHOT"
val hikariVersion = "6.3.0"

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
    maven("https://repo.vao.zone/releases")
    maven("https://repo.vao.zone/snapshots")
    // claimo-api is published here when built locally (./gradlew :api:publishToMavenLocal).
    mavenLocal()
}

dependencies {
    // The Claimo plugin provides these at runtime; we only compile against them.
    compileOnly("io.papermc.paper:paper-api:1.21.8-R0.1-SNAPSHOT")
    compileOnly("zone.vao:claimo-api:$claimoApiVersion")
    // SQL storage. The driver + HikariCP are loaded at runtime via plugin.yml `libraries`.
    compileOnly("com.zaxxer:HikariCP:$hikariVersion")
    // Gson is bundled with Paper/Spigot at runtime; used to read YouTube Data API responses.
    compileOnly("com.google.code.gson:gson:2.11.0")
    implementation("org.jetbrains.kotlin:kotlin-stdlib-jdk8")
}

kotlin {
    jvmToolchain(21)
}

tasks {
    build {
        dependsOn(shadowJar)
    }

    shadowJar {
        archiveFileName.set("ClaimoYouTubeAddon-v${project.version}.jar")
        // Kotlin's stdlib is loaded by Claimo's `libraries` block at runtime, so don't bundle it.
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
