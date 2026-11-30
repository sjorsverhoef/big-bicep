package sjorsverhoef.bigbicep

import com.intellij.testFramework.fixtures.BasePlatformTestCase
import sjorsverhoef.bigbicep.lsp.BicepLanguageServerLocator
import sjorsverhoef.bigbicep.settings.BigBicepSettings
import java.nio.file.Files
import java.nio.file.attribute.PosixFilePermission

class BicepLanguageServerLocatorTest : BasePlatformTestCase() {

    private lateinit var settings: BigBicepSettings

    override fun setUp() {
        super.setUp()
        settings = BigBicepSettings()
    }

    fun testNoCommandWithoutConfiguredServer() {
        assertNull(BicepLanguageServerLocator.resolveLanguageServer(settings))
        assertNull(BicepLanguageServerLocator.resolveCommand(settings))
    }

    fun testCommandUsesConfiguredPaths() {
        val dir = Files.createTempDirectory("bigbicep")
        val dll = Files.createFile(dir.resolve("Bicep.LangServer.dll"))
        val dotnet = Files.createFile(dir.resolve("dotnet"))
        makeExecutable(dotnet)

        settings.languageServerPath = " $dll "
        settings.dotnetPath = dotnet.toString()

        assertEquals(listOf(dotnet.toString(), dll.toString(), "--stdio"), BicepLanguageServerLocator.resolveCommand(settings))
    }

    fun testDotnetIsResolvedFromDotnetRoot() {
        val root = Files.createTempDirectory("dotnetroot")
        val dotnet = Files.createFile(root.resolve("dotnet"))
        makeExecutable(dotnet)

        val resolved = BicepLanguageServerLocator.resolveDotnet(settings, env = mapOf("DOTNET_ROOT" to root.toString(), "PATH" to ""))

        assertEquals(dotnet, resolved)
    }

    fun testStateRoundTripTrimsValues() {
        settings.bicepCliPath = "  /usr/local/bin/bicep "
        val copy = BigBicepSettings().apply { loadState(settings.state) }

        assertEquals("/usr/local/bin/bicep", copy.bicepCliPath)
    }

    private fun makeExecutable(path: java.nio.file.Path) {
        if (path.fileSystem.supportedFileAttributeViews().contains("posix")) {
            Files.setPosixFilePermissions(path, Files.getPosixFilePermissions(path) + PosixFilePermission.OWNER_EXECUTE)
        }
    }
}
