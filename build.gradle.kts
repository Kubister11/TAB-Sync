plugins {
    kotlin("jvm") version "2.4.0"
    // Shades the messenger library + NATS client into the final jar.
    id("com.gradleup.shadow") version "9.0.0"
}

group = "dev.kubister11"
version = "1.0.0"

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")   // Paper API
    maven("https://repo.dmulloy2.net/repository/public/")        // ProtocolLib
    maven("https://jitpack.io")                                  // TAB-API
    maven("https://repo.panda-lang.org/releases")               // LiteCommands
    maven("https://repo.codemc.io/repository/maven-releases/")  // PacketEvents
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:1.21.1-R0.1-SNAPSHOT")
    compileOnly("com.github.NEZNAMY:TAB-API:6.0.0")

    // Bundled (shaded) into the jar.
    implementation("dev.kubister11:messenger:1.0.3")
    // messenger declares the NATS client as provided, so supply it ourselves.
    implementation("io.nats:jnats:2.20.5")
    implementation("dev.rollczi:litecommands-bukkit:3.11.0")
    implementation("com.github.retrooper:packetevents-spigot:2.13.0")

    testImplementation(kotlin("test"))
}

kotlin {
    // messenger 1.0.3 requires Java 25, so every sector must run a Java 25 JVM.
    jvmToolchain(25)
}

tasks.test {
    useJUnitPlatform()
}

tasks.shadowJar {
    archiveClassifier.set("")
    // Paper's plugin remapper rejects duplicate archive entries. packetevents-spigot
    // is itself a plugin jar and ships its own plugin.yml; keep the first (ours,
    // added from the project before dependency jars) and drop dependency copies.
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    // Also drop the metadata files that several shaded dependencies each ship.
    exclude("META-INF/DEPENDENCIES")
    exclude("META-INF/LICENSE", "META-INF/LICENSE.txt", "META-INF/LICENSE/**")
    exclude("META-INF/NOTICE", "META-INF/NOTICE.txt", "META-INF/NOTICE/**")
    exclude("META-INF/*.SF", "META-INF/*.DSA", "META-INF/*.RSA")
    // Relocate the messenger library and the NATS client so they can't clash
    // with other plugins that shade the same libraries.
    relocate("dev.kubister11.messenger", "dev.kubister11.tabsync.libs.messenger")
    relocate("io.nats", "dev.kubister11.tabsync.libs.nats")
    relocate("dev.rollczi.litecommands", "dev.kubister11.tabsync.libs.litecommands")
    // PacketEvents ships two package roots; relocate both.
    relocate("com.github.retrooper.packetevents", "dev.kubister11.tabsync.libs.packetevents")
    relocate("io.github.retrooper.packetevents", "dev.kubister11.tabsync.libs.packetevents.impl")
    // slf4j and adventure are provided by Paper at runtime; don't bundle a second copy.
    dependencies {
        exclude(dependency("org.slf4j:.*"))
        exclude(dependency("net.kyori:.*"))
    }
}

tasks.build {
    dependsOn(tasks.shadowJar)
}
