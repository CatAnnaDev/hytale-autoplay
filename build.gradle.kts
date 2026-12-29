plugins {
    java
}

group = "fr.catanna"
version = "0.33.2"

val hytale = file("${System.getProperty("user.home")}/Library/Application Support/Hytale")
val serverJar = hytale.resolve("install/release/package/game/latest/Server/HytaleServer.jar")

repositories {
    mavenCentral()
}

dependencies {
    compileOnly(files(serverJar))
    testImplementation(files(serverJar))
    testImplementation("org.junit.jupiter:junit-jupiter:5.11.4")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.withType<JavaCompile>().configureEach {
    options.release = 25
    options.encoding = "UTF-8"
}

tasks.test {
    useJUnitPlatform()
    systemProperty("java.util.logging.manager", "com.hypixel.hytale.logger.backend.HytaleLogManager")
    systemProperty("junit.jupiter.execution.parallel.enabled", "true")
    systemProperty("junit.jupiter.execution.parallel.config.strategy", "fixed")
    systemProperty("junit.jupiter.execution.parallel.config.fixed.parallelism", "4")
    testLogging {
        events("passed", "failed")
    }
}

tasks.register<Copy>("installMod") {
    dependsOn(tasks.test)
    from(tasks.jar)
    into(hytale.resolve("UserData/Mods"))
    rename { "autoplay.jar" }
}
