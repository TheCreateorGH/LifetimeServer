plugins {
    java

    id("com.gradleup.shadow") version "9.6.1"
}

fun resolveGitVersion(): String {
    val tags = providers.exec {
        commandLine("git", "tag", "--list")
    }.standardOutput.asText.get().trim()
    if (tags.isEmpty()) {
        return "1.0.0-SNAPSHOT"
    }

    val described = providers.exec {
        commandLine("git", "describe", "--tags", "--always")
    }.standardOutput.asText.get().trim()
    return described.removePrefix("v").ifEmpty {
        "1.0.0-SNAPSHOT"
    }
}

group = "com.tyct/lifetimeserverplugin"
version = resolveGitVersion()

java {
  toolchain.languageVersion.set(JavaLanguageVersion.of(25))
}

repositories {
    mavenCentral()
    maven(url = "https://repo.papermc.io/repository/maven-public/") {
        name = "papermc"
    }
    maven(url = "https://maven.maxhenkel.de/repository/public") {
        name = "simpleVoiceChat"
    }
}


dependencies {
    compileOnly("io.papermc.paper:paper-api:26.3.build.+")
    compileOnly("de.maxhenkel.voicechat:voicechat-api:2.6.27")
    implementation("com.zaxxer:HikariCP:7.1.0")
    implementation("org.xerial:sqlite-jdbc:3.49.1.0")
    testImplementation("org.junit.jupiter:junit-jupiter-api:5.12.2")
    testRuntimeOnly("org.junit.jupiter:junit-jupiter-engine:5.12.2")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher:1.12.2")
}

tasks.withType<JavaCompile> {
    options.encoding = "UTF-8"
    sourceCompatibility = "25"
    targetCompatibility = "25"
}

tasks.processResources {
    val props = mapOf("version" to version)
    inputs.properties(props)
    filteringCharset = "UTF-8"
    filesMatching("plugin.yml") {
        expand(props)
    }
}

tasks.shadowJar {
    archiveClassifier.set("")
}

tasks.jar {
    enabled = false
}

tasks.test {
    useJUnitPlatform()
}
