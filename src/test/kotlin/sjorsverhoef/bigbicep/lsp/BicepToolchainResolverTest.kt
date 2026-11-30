package sjorsverhoef.bigbicep.lsp

import com.intellij.testFramework.fixtures.BasePlatformTestCase
import sjorsverhoef.bigbicep.settings.BigBicepSettings
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.PosixFilePermission

class BicepToolchainResolverTest : BasePlatformTestCase() {

    private lateinit var root: Path
    private lateinit var managed: BicepManagedPaths
    private lateinit var settings: BigBicepSettings
    private val runtimes = mutableMapOf<Path, Int>()

    override fun setUp() {
        super.setUp()
        root = Files.createTempDirectory("bigbicep")
        managed = BicepManagedPaths(root.resolve("managed"))
        settings = BigBicepSettings()
        runtimes.clear()
    }

    private fun resolver(env: Map<String, String> = emptyMap()) = BicepToolchainResolver(
        managedPaths = managed,
        env = env,
        windows = false,
        mac = false,
        userHome = root.resolve("home"),
        runtimeCheck = { dotnet, major -> runtimes[dotnet.toAbsolutePath()] == major },
    )

    fun testLanguageServerMissingReportsConfiguredVersion() {
        settings.languageServerVersion = "v0.40.0"
        assertEquals(BicepToolchainResolution.LanguageServerMissing("0.40.0"), resolver().resolve(settings))
        assertEquals(managed.root.resolve("langserver/0.40.0/Bicep.LangServer.dll"), resolver().managedLanguageServerDll(settings))
    }

    fun testDefaultVersionWhenNotConfigured() {
        assertEquals(BicepToolchainResolution.LanguageServerMissing(BicepReleases.DEFAULT_LANGUAGE_SERVER_VERSION), resolver().resolve(settings))
    }

    fun testInvalidLanguageServerPath() {
        settings.languageServerPath = root.resolve("nope.dll").toString()
        assertTrue(resolver().resolve(settings) is BicepToolchainResolution.InvalidSettings)
    }

    fun testDotnetMissingUsesRuntimeConfigMajor() {
        val dll = managedServer(requiredMajor = 9)
        assertEquals(BicepToolchainResolution.DotnetMissing(dll, 9), resolver().resolve(settings))
    }

    fun testPrefersManagedDotnetThenDotnetRootThenPath() {
        val dll = managedServer(requiredMajor = 10)
        val pathDotnet = executable(root.resolve("bin/dotnet")).also { runtimes[it] = 10 }
        val rootDotnet = executable(root.resolve("dotnetroot/dotnet")).also { runtimes[it] = 10 }
        val env = mapOf("DOTNET_ROOT" to rootDotnet.parent.toString(), "PATH" to pathDotnet.parent.toString())

        assertEquals(BicepToolchainResolution.Ready(BicepToolchain(rootDotnet, dll)), resolver(env).resolve(settings))

        val managedDotnet = executable(managed.dotnetExecutable(windows = false)).also { runtimes[it] = 10 }
        assertEquals(BicepToolchainResolution.Ready(BicepToolchain(managedDotnet, dll)), resolver(env).resolve(settings))
    }

    fun testSkipsDotnetWithoutRequiredRuntime() {
        val dll = managedServer(requiredMajor = 10)
        val old = executable(root.resolve("old/dotnet")).also { runtimes[it] = 8 }
        val good = executable(root.resolve("good/dotnet")).also { runtimes[it] = 10 }
        val env = mapOf("PATH" to listOf(old.parent, good.parent).joinToString(java.io.File.pathSeparator))

        assertEquals(BicepToolchainResolution.Ready(BicepToolchain(good, dll)), resolver(env).resolve(settings))
    }

    fun testConfiguredDotnetWithoutRuntimeIsInvalid() {
        managedServer(requiredMajor = 10)
        val dotnet = executable(root.resolve("custom/dotnet")).also { runtimes[it] = 8 }
        settings.dotnetPath = dotnet.toString()

        val resolution = resolver().resolve(settings)
        assertTrue(resolution.toString(), resolution is BicepToolchainResolution.InvalidSettings)
    }

    fun testCommandLine() {
        val dll = managedServer(requiredMajor = 10)
        val dotnet = executable(root.resolve("bin/dotnet")).also { runtimes[it] = 10 }
        settings.dotnetPath = " $dotnet "

        val ready = resolver().resolve(settings) as BicepToolchainResolution.Ready
        assertEquals(listOf(dotnet.toString(), dll.toString(), "--stdio"), ready.toolchain.command)
    }

    fun testSettingsRoundTrip() {
        settings.languageServerVersion = " v0.41.0 "
        settings.autoInstallDotnet = false
        val copy = BigBicepSettings().apply { loadState(settings.state) }

        assertEquals("0.41.0", copy.languageServerVersion)
        assertFalse(copy.autoInstallDotnet)
    }

    private fun managedServer(requiredMajor: Int): Path {
        val dll = managed.languageServerDll(BicepReleases.DEFAULT_LANGUAGE_SERVER_VERSION)
        Files.createDirectories(dll.parent)
        Files.createFile(dll)
        Files.writeString(
            dll.resolveSibling(BicepReleases.LANGUAGE_SERVER_RUNTIME_CONFIG),
            """{"runtimeOptions":{"framework":{"name":"Microsoft.NETCore.App","version":"$requiredMajor.0.0"}}}""",
        )
        return dll
    }

    private fun executable(path: Path): Path {
        Files.createDirectories(path.parent)
        Files.createFile(path)
        if (path.fileSystem.supportedFileAttributeViews().contains("posix")) {
            Files.setPosixFilePermissions(path, Files.getPosixFilePermissions(path) + PosixFilePermission.OWNER_EXECUTE)
        }
        return path
    }
}
