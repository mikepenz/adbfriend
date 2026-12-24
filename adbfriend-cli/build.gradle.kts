import com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar
import org.gradle.api.artifacts.component.ModuleComponentIdentifier

plugins {
    id("com.mikepenz.convention.kotlin")
    id("application")
    id("com.mikepenz.convention.compose")
    alias(libs.plugins.shadow)
    alias(libs.plugins.buildconfig)
    alias(baseLibs.plugins.aboutLibraries)
}

kotlin {
    sourceSets {
        dependencies {
            implementation(projects.shared)
            implementation(libs.clikt)
            // implementation(libs.mordant)
            implementation(libs.slf4j)
            implementation(baseLibs.aboutlibraries.core) // aboutlibraries

            implementation(compose.runtime) { require(true) }
            implementation(compose.components.resources) {
                exclude("org.jetbrains.compose.foundation")
            }
            implementation(libs.kotlinx.io.core)
            implementation(libs.mcp.kotlin)
            implementation(platform(libs.ktor.bom))
            implementation("io.ktor:ktor-server-netty")
        }
    }
}

dependencies {
    testImplementation(kotlin("test"))
}

application {
    applicationName = "adbfriend-cli"
    mainClass = "com.mikepenz.adbfriend.MainKt"
    version = property("VERSION_NAME").toString()
    applicationDefaultJvmArgs = listOf("--enable-native-access=ALL-UNNAMED")
}

// Compose ships an empty `runtime-desktop` jar with the same file name as the androidx one it points to,
// which `distZip` and `distTar` can't both put into `lib/`
val composeRuntimeStub = configurations.named("runtimeClasspath").map { classpath ->
    classpath.incoming.artifactView {
        componentFilter { it is ModuleComponentIdentifier && it.group == "org.jetbrains.compose.runtime" && it.module == "runtime-desktop" }
    }.files.files
}
distributions.main {
    contents {
        exclude { it.file in composeRuntimeStub.get() }
    }
}

// Covers `./gradlew run` as well as ad-hoc JavaExec tasks IDEs generate for "Run main()",
// which don't go through the `application` block's `applicationDefaultJvmArgs`.
tasks.withType<JavaExec>().configureEach {
    jvmArgs("--enable-native-access=ALL-UNNAMED")
}

buildConfig {
    buildConfigField("APP_VERSION", provider { "${project.version}" })
}

aboutLibraries {
    library {
        duplicationMode = com.mikepenz.aboutlibraries.plugin.DuplicateMode.MERGE
    }
    export {
        outputFile = file("src/main/composeResources/files/aboutlibraries.json")
    }
}

tasks.named("shadowJar", ShadowJar::class.java) {
    minimize {
        exclude(dependency("com.github.ajalt.mordant:.*:.*"))
        exclude(dependency("org.slf4j:.*:.*"))
        // loaded via ServiceLoader, minimize would strip it and `--sse` fails at startup
        exclude(dependency("io.ktor:ktor-serialization-kotlinx-json.*:.*"))
    }
    manifest {
        attributes("Enable-Native-Access" to "ALL-UNNAMED")
    }
}