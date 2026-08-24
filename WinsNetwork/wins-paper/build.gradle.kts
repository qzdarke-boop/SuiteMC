plugins {
    `java-library`
    id("com.gradleup.shadow") version "8.3.5"
}

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
    maven("https://repo.extendedclip.com/content/repositories/placeholderapi/")
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:1.21.8-R0.1-SNAPSHOT")
    compileOnly("me.clip:placeholderapi:2.11.6")
    compileOnly("net.luckperms:api:5.4")
    implementation(project(":wins-common"))
    implementation("redis.clients:jedis:5.2.0")
    implementation("org.xerial:sqlite-jdbc:3.46.0.0")
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(21))
    }
}

tasks {
    compileJava {
        options.encoding = "UTF-8"
    }
    processResources {
        filesMatching("plugin.yml") {
            expand("version" to "1.0.0")
        }
    }
    shadowJar {
        archiveBaseName.set("WinsPaper")
        archiveClassifier.set("")
        relocate("redis.clients", "com.rede.wins.paper.libs.redis")
        relocate("org.apache.commons.pool2", "com.rede.wins.paper.libs.pool2")
        relocate("com.google.gson", "com.rede.wins.paper.libs.gson")
    }
    build {
        dependsOn(shadowJar)
    }
}
