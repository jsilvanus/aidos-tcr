plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.compose")
    id("maven-publish")
}

group = "dev.aidos.tcr"
// The library version is the literal below: ManifestIo reads it from this line (ManifestSyncTest).
version = "0.1.0"
// CI publishes with -PtcrPublishVersion=0.1.0-build.<run>+<sha>, so every merge to main gets its own
// immutable GitHub Packages version (see .github/workflows/publish.yml). Local builds keep 0.1.0.
(findProperty("tcrPublishVersion") as String?)?.let { version = it }

publishing {
    repositories {
        // GitHub Packages Maven registry for this repo. Consumers (Dictator) read it with a token that has
        // read:packages; CI uses the workflow's GITHUB_TOKEN.
        maven {
            name = "GitHubPackages"
            url = uri("https://maven.pkg.github.com/jsilvanus/aidos-tcr")
            credentials {
                username = System.getenv("GITHUB_ACTOR") ?: "token"
                password = System.getenv("GITHUB_TOKEN") ?: ""
            }
        }
    }
}

kotlin {
    jvmToolchain(21)
    // Consumers (aidos Engine, Amp) run on JDK 17 and Android; bytecode above 17 fails there with
    // UnsupportedClassVersionError, so build on 21 but emit 17.
    jvm {
        compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
    }

    sourceSets {
        commonMain.dependencies {
            implementation(compose.runtime)
            implementation(compose.foundation)
            implementation(compose.material3)
            implementation(compose.materialIconsExtended)
            implementation(compose.ui)
            implementation(compose.components.resources)
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.9.0")
            implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
            implementation("org.jetbrains.kotlinx:kotlinx-datetime:0.6.1")
        }

        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.9.0")
        }

        val jvmTest by getting {
            dependencies {
                @OptIn(org.jetbrains.compose.ExperimentalComposeLibrary::class)
                implementation(compose.uiTest)
            }
        }

        val jvmMain by getting {
            dependencies {
                implementation(compose.desktop.currentOs)
            }
        }
    }
}

tasks.withType<Test>().configureEach {
    // The manifest tests read these files directly, so they must invalidate Gradle's test cache.
    inputs.dir("manifest")
    inputs.file("README.md")
    inputs.dir("src/commonMain/kotlin")
    // Lets `-Dtcr.updateManifest=true` reach the test JVM (see ManifestSyncTest).
    System.getProperty("tcr.updateManifest")?.let { systemProperty("tcr.updateManifest", it) }
}

tasks.withType<JavaCompile>().configureEach {
    sourceCompatibility = "17"
    targetCompatibility = "17"
}
