package sjorsverhoef.bigbicep.lsp

import com.intellij.openapi.util.SystemInfo
import com.intellij.util.EnvironmentUtil
import sjorsverhoef.bigbicep.settings.BigBicepSettings
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

/** Everything needed to launch the language server. */
data class BicepToolchain(val dotnet: Path, val languageServerDll: Path) {
    val command: List<String> get() = listOf(dotnet.toString(), languageServerDll.toString(), "--stdio")
}

sealed interface BicepToolchainResolution {
    data class Ready(val toolchain: BicepToolchain) : BicepToolchainResolution

    /** No usable `Bicep.LangServer.dll`; [version] is the release that should be downloaded. */
    data class LanguageServerMissing(val version: String) : BicepToolchainResolution

    /** The server exists but no `dotnet` with the required `Microsoft.NETCore.App` major version was found. */
    data class DotnetMissing(val languageServerDll: Path, val requiredMajorVersion: Int) : BicepToolchainResolution

    /** A path configured in the settings is unusable; [message] is user-facing. */
    data class InvalidSettings(val message: String) : BicepToolchainResolution
}

/**
 * Locates the `dotnet` host and `Bicep.LangServer.dll`.
 *
 * Language server lookup: settings override → plugin-managed download for the configured version.
 * `dotnet` lookup: settings override → plugin-managed install → `DOTNET_ROOT` → `PATH` → well-known locations;
 * among those only hosts that ship the runtime major version required by the server's `runtimeconfig.json` qualify.
 */
class BicepToolchainResolver(
    private val managedPaths: BicepManagedPaths = BicepManagedPaths.default,
    private val env: Map<String, String> = EnvironmentUtil.getEnvironmentMap(),
    private val windows: Boolean = SystemInfo.isWindows,
    private val mac: Boolean = SystemInfo.isMac,
    private val userHome: Path = Paths.get(System.getProperty("user.home")),
    private val runtimeCheck: (dotnet: Path, major: Int) -> Boolean = DotnetRuntimes::hasNetCoreApp,
) {

    fun resolve(settings: BigBicepSettings): BicepToolchainResolution {
        val dll = when (val server = resolveLanguageServer(settings)) {
            is ServerLookup.Found -> server.dll
            is ServerLookup.Invalid -> return BicepToolchainResolution.InvalidSettings(server.message)
            ServerLookup.Missing -> return BicepToolchainResolution.LanguageServerMissing(languageServerVersion(settings))
        }
        val requiredMajor = DotnetRuntimes.requiredMajorVersion(dll.resolveSibling(BicepReleases.LANGUAGE_SERVER_RUNTIME_CONFIG))
            ?: DEFAULT_REQUIRED_MAJOR

        settings.dotnetPath.takeIf { it.isNotBlank() }?.let { configured ->
            val path = Paths.get(configured)
            if (!isExecutable(path)) return BicepToolchainResolution.InvalidSettings(
                "The configured dotnet executable does not exist or is not executable: $configured",
            )
            if (!runtimeCheck(path, requiredMajor)) return BicepToolchainResolution.InvalidSettings(
                "The configured dotnet executable has no Microsoft.NETCore.App $requiredMajor runtime: $configured",
            )
            return BicepToolchainResolution.Ready(BicepToolchain(path, dll))
        }

        val dotnet = dotnetCandidates().firstOrNull { isExecutable(it) && runtimeCheck(it, requiredMajor) }
            ?: return BicepToolchainResolution.DotnetMissing(dll, requiredMajor)
        return BicepToolchainResolution.Ready(BicepToolchain(dotnet, dll))
    }

    fun languageServerVersion(settings: BigBicepSettings): String =
        settings.languageServerVersion.takeIf { it.isNotBlank() }?.removePrefix("v") ?: BicepReleases.DEFAULT_LANGUAGE_SERVER_VERSION

    fun managedLanguageServerDll(settings: BigBicepSettings): Path = managedPaths.languageServerDll(languageServerVersion(settings))

    fun managedDotnet(): Path = managedPaths.dotnetExecutable(windows)

    /** All `dotnet` locations to probe, most specific first. Existence is not checked. */
    fun dotnetCandidates(): List<Path> {
        val exe = if (windows) "dotnet.exe" else "dotnet"
        return buildList {
            add(managedDotnet())
            env["DOTNET_ROOT"]?.takeIf { it.isNotBlank() }?.let { add(Paths.get(it, exe)) }
            env["PATH"]?.split(File.pathSeparator)?.filter { it.isNotBlank() }?.forEach { add(Paths.get(it, exe)) }
            when {
                windows -> {
                    env["ProgramFiles"]?.let { add(Paths.get(it, "dotnet", exe)) }
                    env["LOCALAPPDATA"]?.let { add(Paths.get(it, "Microsoft", "dotnet", exe)) }
                    add(userHome.resolve(".dotnet").resolve(exe))
                }
                mac -> {
                    add(Paths.get("/usr/local/share/dotnet", exe))
                    add(Paths.get("/opt/homebrew/opt/dotnet/libexec", exe))
                    add(userHome.resolve(".dotnet").resolve(exe))
                }
                else -> {
                    add(Paths.get("/usr/share/dotnet", exe))
                    add(Paths.get("/usr/lib/dotnet", exe))
                    add(Paths.get("/usr/lib64/dotnet", exe))
                    add(userHome.resolve(".dotnet").resolve(exe))
                }
            }
        }.distinct()
    }

    private fun resolveLanguageServer(settings: BigBicepSettings): ServerLookup {
        settings.languageServerPath.takeIf { it.isNotBlank() }?.let { configured ->
            val path = Paths.get(configured)
            return if (Files.isRegularFile(path)) ServerLookup.Found(path)
            else ServerLookup.Invalid("The configured Bicep.LangServer.dll does not exist: $configured")
        }
        val managed = managedLanguageServerDll(settings)
        return if (Files.isRegularFile(managed)) ServerLookup.Found(managed) else ServerLookup.Missing
    }

    private sealed interface ServerLookup {
        data class Found(val dll: Path) : ServerLookup
        data class Invalid(val message: String) : ServerLookup
        data object Missing : ServerLookup
    }

    private fun isExecutable(path: Path): Boolean = Files.isRegularFile(path) && (windows || Files.isExecutable(path))

    companion object {
        /** Used when the server directory has no runtimeconfig (e.g. a user-provided build). */
        const val DEFAULT_REQUIRED_MAJOR = 10
    }
}
