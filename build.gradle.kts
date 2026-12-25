plugins {
    id("java-library")
    id("idea")
    id("net.neoforged.moddev") version "2.0.107"
}

val mod_id: String by project
val mod_version: String by project
val mod_group_id: String by project
val minecraft_version: String by project

version = mod_version
group = mod_group_id

base {
    archivesName.set("$mod_id-$minecraft_version-neoforge")
}

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(21))
}

// In-game tests, kept out of the released jar.
val gametest: SourceSet = sourceSets.create("gametest") {
    compileClasspath += sourceSets.main.get().output
    runtimeClasspath += sourceSets.main.get().output
}

neoForge {
    version = project.property("neo_version") as String

    parchment {
        mappingsVersion = project.property("parchment_mappings_version") as String
        minecraftVersion = project.property("parchment_minecraft_version") as String
    }

    addModdingDependenciesTo(gametest)

    val main = mods.create(mod_id) {
        sourceSet(sourceSets.main.get())
    }
    val withTests = mods.create("${mod_id}_gametest") {
        sourceSet(sourceSets.main.get())
        sourceSet(gametest)
    }

    runs {
        create("client") {
            client()
            gameDirectory = file("run-client")
        }
        create("server") {
            server()
            gameDirectory = file("run-server")
            programArgument("--nogui")
        }
        create("gameTestServer") {
            type = "gameTestServer"
            sourceSet = gametest
            gameDirectory = file("run-gametest")
            systemProperty("neoforge.enabledGameTestNamespaces", mod_id)
        }
        configureEach {
            loadedMods.set(setOf(if (name == "gameTestServer") withTests else main))
            logLevel = org.slf4j.event.Level.INFO
        }
    }

    unitTest {
        enable()
        testedMod = main
        loadedMods.set(setOf(main))
    }
}

repositories {
    mavenCentral()
    exclusiveContent {
        forRepository { maven { name = "Modrinth"; url = uri("https://api.modrinth.com/maven") } }
        filter { includeGroup("maven.modrinth") }
    }
    exclusiveContent {
        forRepository { maven { name = "GeckoLib"; url = uri("https://dl.cloudsmith.io/public/geckolib3/geckolib/maven/") } }
        filter { includeGroupAndSubgroups("software.bernie.geckolib") }
    }
    exclusiveContent {
        forRepository { maven { name = "Iron's libraries"; url = uri("https://code.redspace.io/releases") } }
        filter { includeGroup("io.redspace") }
    }
}

// Iron's Artifice and the two mods it needs. Players never need them: they are here to compile the link against and to
// be there in the client and server runs. Nothing of theirs goes into our jar.
val ironsArtifice: Configuration by configurations.creating { isTransitive = false }
val localRuntime: Configuration by configurations.creating { extendsFrom(ironsArtifice) }

configurations {
    runtimeClasspath { extendsFrom(localRuntime) }
    named("gametestCompileOnly") { extendsFrom(ironsArtifice) }
    // The in-game tests run with this mod alone, which is how it must always work; -Pwith_mods adds the others.
    if (providers.gradleProperty("with_mods").isPresent) {
        named("gametestRuntimeOnly") { extendsFrom(localRuntime) }
    }
}

dependencies {
    ironsArtifice("maven.modrinth:irons-artifice:${project.property("irons_artifice_modrinth_id")}")
    ironsArtifice("software.bernie.geckolib:geckolib-neoforge-$minecraft_version:${project.property("geckolib_version")}")
    ironsArtifice("io.redspace:irons_lib:${project.property("irons_lib_version")}")
    compileOnly("maven.modrinth:irons-artifice:${project.property("irons_artifice_modrinth_id")}")

    // Any other mod to try alongside: put its jar in dev-mods/, which is not uploaded.
    localRuntime(fileTree("dev-mods") { include("*.jar") })

    testImplementation(platform("org.junit:junit-bom:5.10.2"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.test {
    useJUnitPlatform()
    systemProperty("bhhorses.resources", file("src/main/resources").path)
    inputs.dir("src/main/resources")
}

tasks.withType<ProcessResources>().configureEach {
    val props = listOf(
        "minecraft_version_range", "neo_version_range", "loader_version_range", "mod_id", "mod_name",
        "mod_license", "mod_version", "mod_authors", "mod_description"
    ).associateWith { project.property(it) }
    inputs.properties(props)
    filesMatching("META-INF/neoforge.mods.toml") { expand(props) }
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
}

idea {
    module {
        isDownloadSources = true
    }
}
