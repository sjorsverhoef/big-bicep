import org.jetbrains.changelog.Changelog
import org.jetbrains.changelog.markdownToHTML
import org.jetbrains.intellij.platform.gradle.IntelliJPlatformType
import org.jetbrains.intellij.platform.gradle.TestFrameworkType

plugins {
    id("org.jetbrains.kotlin.jvm")
    id("org.jetbrains.intellij.platform")
    id("org.jetbrains.changelog")
}

val pluginVersion = providers.gradleProperty("pluginVersion")
val pluginSinceBuild = providers.gradleProperty("pluginSinceBuild")
val platformVersion = providers.gradleProperty("platformVersion")
val lsp4ijVersion = providers.gradleProperty("lsp4ijVersion")
val riderVerifierVersion = providers.gradleProperty("riderVerifierVersion")
val zipSignerVersion = providers.gradleProperty("zipSignerVersion")

group = providers.gradleProperty("pluginGroup").get()
version = pluginVersion.get()

kotlin {
    jvmToolchain(21)
}

dependencies {
    testImplementation("junit:junit:4.13.2")

    // IntelliJ Platform Gradle Plugin Dependencies Extension - read more: https://plugins.jetbrains.com/docs/intellij/tools-intellij-platform-gradle-plugin-dependencies-extension.html
    intellijPlatform {
        intellijIdea(platformVersion)

        bundledPlugin("org.jetbrains.plugins.textmate")
        bundledPlugin("com.intellij.modules.json")
        plugin(lsp4ijVersion.map { "com.redhat.devtools.lsp4ij:$it" })

        pluginVerifier()
        zipSigner(zipSignerVersion)
        testFramework(TestFrameworkType.Platform)
    }
}

// Configure IntelliJ Platform Gradle Plugin - read more: https://plugins.jetbrains.com/docs/intellij/tools-intellij-platform-gradle-plugin-extension.html
intellijPlatform {
    pluginConfiguration {
        version = pluginVersion

        // Extract the <!-- Plugin description --> section from README.md and provide for the plugin's manifest
        description = providers.fileContents(layout.projectDirectory.file("README.md")).asText.map {
            val start = "<!-- Plugin description -->"
            val end = "<!-- Plugin description end -->"

            with(it.lines()) {
                if (!containsAll(listOf(start, end))) {
                    throw GradleException("Plugin description section not found in README.md:\n$start ... $end")
                }
                subList(indexOf(start) + 1, indexOf(end)).joinToString("\n").let(::markdownToHTML)
            }
        }

        val changelog = project.changelog
        // Get the latest available change notes from the changelog file
        changeNotes = pluginVersion.map { version ->
            with(changelog) {
                renderItem(
                    (getOrNull(version) ?: getUnreleased())
                        .withHeader(false)
                        .withEmptySections(false),
                    Changelog.OutputType.HTML,
                )
            }
        }

        ideaVersion {
            sinceBuild = pluginSinceBuild
            // No until-build: rely on the Plugin Verifier for forward compatibility checks.
            untilBuild = provider { null }
        }
    }

    signing {
        certificateChain = providers.environmentVariable("CERTIFICATE_CHAIN")
        privateKey = providers.environmentVariable("PRIVATE_KEY")
        password = providers.environmentVariable("PRIVATE_KEY_PASSWORD")
    }

    publishing {
        token = providers.environmentVariable("PUBLISH_TOKEN")
        // The pluginVersion is based on the SemVer (https://semver.org) and supports pre-release labels, like 2.1.7-alpha.3
        // Specify pre-release label to publish the plugin in a custom Release Channel automatically. Read more:
        // https://plugins.jetbrains.com/docs/intellij/deployment.html#specifying-a-release-channel
        channels = pluginVersion.map { listOf(it.substringAfter('-', "").substringBefore('.').ifEmpty { "default" }) }
    }

    pluginVerification {
        ides {
            recommended()
            // Rider is the primary target audience (Azure / .NET developers); verify it explicitly.
            create(IntelliJPlatformType.Rider, riderVerifierVersion.get()) { useInstaller = false }
        }
    }
}

// Configure Gradle Changelog Plugin - read more: https://github.com/JetBrains/gradle-changelog-plugin
changelog {
    groups.empty()
    repositoryUrl = providers.gradleProperty("pluginRepositoryUrl")
}

// The TextMate bundle must exist as real files on disk (TextMateBundleProvider returns a java.nio.file.Path),
// so it is shipped next to lib/ inside the plugin distribution instead of inside the jar.
val textMateBundleDir = layout.projectDirectory.dir("src/main/textmate")

// `./gradlew runRider` starts a Rider sandbox with the plugin. Pass -PriderLocalPath=/path/to/Rider.app (or put
// riderLocalPath into ~/.gradle/gradle.properties) to reuse an installed Rider instead of downloading one.
intellijPlatformTesting.runIde.register("runRider") {
    val localRider = providers.gradleProperty("riderLocalPath")
    if (localRider.isPresent) {
        localPath = layout.projectDirectory.dir(localRider.get())
    } else {
        type = IntelliJPlatformType.Rider
        version = riderVerifierVersion
        useInstaller = false
    }
}

tasks {
    // Applies to prepareSandbox, prepareTestSandbox and the per-task variants such as prepareSandbox_runIde.
    withType<org.jetbrains.intellij.platform.gradle.tasks.PrepareSandboxTask>().configureEach {
        from(textMateBundleDir) {
            into("${intellijPlatform.projectName.get()}/textmate")
        }
    }

    test {
        systemProperty("bigbicep.textmate.dir", textMateBundleDir.asFile.absolutePath)
    }

    publishPlugin {
        dependsOn(patchChangelog)
    }
}
