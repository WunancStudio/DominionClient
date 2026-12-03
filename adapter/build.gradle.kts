plugins {
    id("java-library")
}

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:26.3.build.+")
    // Compile-time only: Dominion provides the API at runtime, it must never be bundled in the jar.
    compileOnly("cn.lunadeer:DominionAPI:4.9.7")
}

java {
    toolchain.languageVersion = JavaLanguageVersion.of(25)
}

tasks.jar {
    // Server plugin file name: DominionClient-adapter-<version>.jar
    archiveBaseName.set("DominionClient-adapter")
}

tasks {
    withType<JavaCompile>().configureEach {
        options.encoding = "UTF-8"
    }
    processResources {
        val props = mapOf("version" to version, "description" to project.description)
        filesMatching("plugin.yml") {
            expand(props)
        }
    }
}
