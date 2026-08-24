plugins {
    `java-library`
    id("com.gradleup.shadow") version "8.3.5"
}

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
}

dependencies {
    compileOnly("com.velocitypowered:velocity-api:3.4.0-SNAPSHOT")
    annotationProcessor("com.velocitypowered:velocity-api:3.4.0-SNAPSHOT")
    implementation(project(":wins-common"))
    implementation("org.yaml:snakeyaml:2.3")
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
    shadowJar {
        archiveBaseName.set("WinsProxy")
        archiveClassifier.set("")
        relocate("org.yaml.snakeyaml", "com.rede.wins.proxy.libs.snakeyaml")
        relocate("redis.clients", "com.rede.wins.proxy.libs.redis")
        relocate("org.apache.commons.pool2", "com.rede.wins.proxy.libs.pool2")
        relocate("com.google.gson", "com.rede.wins.proxy.libs.gson")
    }
    build {
        dependsOn(shadowJar)
    }
}
