import com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar
import de.undercouch.gradle.tasks.download.Download

plugins {
    id("java")
    id("io.papermc.paperweight.userdev") version "2.0.0-beta.24"
    id("xyz.jpenilla.run-paper") version "3.2.0"
    id("com.gradleup.shadow") version "9.4.2"
    id("com.modrinth.minotaur") version "2.+"
    id("de.undercouch.download") version "5.7.0"
}

repositories {
    mavenCentral()
    gradlePluginPortal()
    maven {
        name = "papermc"
        url = uri("https://repo.papermc.io/repository/maven-public/")
    }
    maven { url = uri("https://repo.codemc.io/repository/maven-releases/") }
}

val groupId: String = providers.gradleProperty("groupId").get()
val projectVersion: String = providers.gradleProperty("projectVersion").get()

group = groupId
version = projectVersion

val paperApiVersion: String = providers.gradleProperty("paperApiVersion").get()
val serverType: String = providers.gradleProperty("serverType").get()
val packetEventsVersion: String = providers.gradleProperty("packetEventsVersion").get()
val bStatsVersion: String = providers.gradleProperty("bStatsVersion").get()
val configUpdaterVersion: String = providers.gradleProperty("configUpdaterVersion").get()

dependencies {
    // PaperMC (via paperweight)
    paperweight.paperDevBundle(paperApiVersion)
    // bStats (shaded jar)
    implementation("org.bstats:bstats-bukkit:$bStatsVersion")
    // Configuration file
    implementation("com.tchristofferson:ConfigUpdater:$configUpdaterVersion")
    // PacketEvents (optional plugin)
    compileOnly("com.github.retrooper:packetevents-spigot:$packetEventsVersion")
    testImplementation("com.github.retrooper:packetevents-spigot:$packetEventsVersion")
    // JUnit & Mockito
    testImplementation(platform("org.junit:junit-bom:6.0.1"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testImplementation("org.mockito:mockito-core:5.+")
    testImplementation("org.mockito:mockito-junit-jupiter:5.+")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

val localServerDir = "local-server" // Change the server directory here
val serverPort = 25565              // Change the server port here

val sanitizedPaperVersion = paperApiVersion
    .replace(Regex("\\.build.*"), "") // 26.1.2.build.+        ->  26.1.2
    .replace("-R0.1-SNAPSHOT", "")     // 1.20.6-R0.1-SNAPSHOT  ->  1.20.6
val paperMajorVersion = sanitizedPaperVersion.split('.')[0].toInt()
val paperMinorVersion = sanitizedPaperVersion.split('.')[1].toInt()

tasks {
    runServer {
        version.set(sanitizedPaperVersion)
        runDirectory.set(file("$localServerDir/$serverType-$sanitizedPaperVersion"))

        // Select custom server type (otherwise defaults to Paper)
        if (serverType == "purpur") {
            serverJar(file("$localServerDir/downloaded-jar/purpur-$sanitizedPaperVersion.jar"))
            dependsOn("downloadPurpurJar")
        }

        // Add custom JVM arguments
        val customJvmArgs = mutableListOf(
            "-Dcom.mojang.eula.agree=true", "-Dserver.port=$serverPort"
        )

        // Check if debug mode is enabled
        if (providers.gradleProperty("keepillegalblocks.debug").isPresent) customJvmArgs.add("-Dkeepillegalblocks.debug=true")

        jvmArgs(customJvmArgs)
        println("Starting $serverType-$sanitizedPaperVersion server with JVM args: $jvmArgs")

        // Configure server properties
        doFirst {
            val serverProperties = file("$localServerDir/$serverType-$sanitizedPaperVersion/server.properties")
            val bukkitYml = file("$localServerDir/$serverType-$sanitizedPaperVersion/bukkit.yml")
            val paperGlobalYml = file("$localServerDir/$serverType-$sanitizedPaperVersion/config/paper-global.yml")
            val bStatsConfigYml = file("$localServerDir/$serverType-$sanitizedPaperVersion/plugins/bStats/config.yml")

            listOf(serverProperties, bukkitYml, paperGlobalYml, bStatsConfigYml).forEach { file ->
                file.parentFile.mkdirs()
            }
            serverProperties.writeText(
                """
                enable-command-block=true
                difficulty=peaceful
                gamemode=creative
                level-type=minecraft\:flat
                motd=A local ${serverType.replaceFirstChar { it.uppercase() }} server
                online-mode=false
                """.trimIndent()
            )
            if (paperMajorVersion < 26 || (paperMajorVersion == 26 && paperMinorVersion < 4)) { // Before 26.4
                serverProperties.writeText(
                    """
                    allow-nether=false
                    """.trimIndent()
                )
                bukkitYml.writeText(
                    """
                    settings:
                      allow-end: false
                    """.trimIndent()
                )
            } else {
                paperGlobalYml.writeText( // Config files were merged in paper-global.yml since 26.4
                    """
                    misc:
                      enable-end: false
                      enable-nether: false
                    """.trimIndent()
                )
            }
            bStatsConfigYml.writeText("enabled: false") // Disable bStats
        }
    }

    named<ShadowJar>("shadowJar") {
        configurations = listOf(project.configurations.runtimeClasspath.get())
        archiveClassifier.set("") // Remove the "-all" classifier

        dependencies {
            exclude {
                it.moduleGroup != "org.bstats" && it.moduleGroup != "com.tchristofferson"
            }
        }

        relocate("org.bstats", project.group.toString())
        relocate("com.tchristofferson", project.group.toString())
    }

    register("downloadPurpurJar", Download::class) {
        src("https://api.purpurmc.org/v2/purpur/$sanitizedPaperVersion/latest/download")
        dest(file("$localServerDir/downloaded-jar/purpur-$sanitizedPaperVersion.jar"))
        onlyIf { !dest.exists() }
    }

    jar {
        enabled = false // Disable JAR in favor of ShadowJAR
    }

    assemble {
        dependsOn("shadowJar")
    }

    named("modrinth") {
        dependsOn("modrinthSyncBody") // Sync body on every Modrinth publishing
    }

    test {
        useJUnitPlatform()
        jvmArgs("-XX:+EnableDynamicAgentLoading")
    }
}

val projectVersionType: String = providers.gradleProperty("projectVersionType").get()
val supportedGameVersions: String = providers.gradleProperty("supportedGameVersions").get()
val compatibleLoaders: String = providers.gradleProperty("compatibleLoaders").get()

modrinth {
    token.set(providers.environmentVariable("MODRINTH_TOKEN"))
    projectId.set(providers.environmentVariable("MODRINTH_PROJECT_ID"))

    versionNumber.set(projectVersion)
    versionType.set(projectVersionType)
    gameVersions.addAll(supportedGameVersions.split(","))
    loaders.addAll(compatibleLoaders.split(","))

    changelog.set(file("changelogs/$projectVersion.md").readText())
    syncBodyFrom.set(file("MODRINTH_README.md").readText())

    uploadFile.set(tasks.shadowJar)

    dependencies {
        // https://modrinth.com/plugin/packetevents/versions
        optional.version("packetevents", "$packetEventsVersion+spigot")
    }
}

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(resolveJavaVersion()))
}

fun resolveJavaVersion(): Int {
    return when {
        paperMajorVersion == 1 -> 21 // Java 21: Minecraft versions 1.20.5 to 1.21.11
        else -> 25                   // Java 25: since Minecraft 26.1
    }
}
