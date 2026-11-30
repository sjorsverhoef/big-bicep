package sjorsverhoef.bigbicep.lsp

import com.intellij.openapi.application.PathManager
import java.nio.file.Path

/** Release coordinates of the Bicep language server managed by the plugin. */
object BicepReleases {
    /** Bicep release used when the user has not pinned another version in the settings. */
    const val DEFAULT_LANGUAGE_SERVER_VERSION = "0.49.2"

    const val LANGUAGE_SERVER_DLL = "Bicep.LangServer.dll"
    const val LANGUAGE_SERVER_RUNTIME_CONFIG = "Bicep.LangServer.runtimeconfig.json"

    fun languageServerZipUrl(version: String): String =
        "https://github.com/Azure/bicep/releases/download/v${version.removePrefix("v")}/bicep-langserver.zip"

    fun dotnetInstallScriptUrl(windows: Boolean): String =
        if (windows) "https://dot.net/v1/dotnet-install.ps1" else "https://dot.net/v1/dotnet-install.sh"
}

/**
 * Directory layout of everything the plugin downloads itself:
 *
 * ```
 * <root>/langserver/<version>/Bicep.LangServer.dll
 * <root>/dotnet/dotnet
 * ```
 *
 * `root` defaults to `<IDE system dir>/big-bicep`; tests pass their own root.
 */
class BicepManagedPaths(val root: Path) {
    val languageServersDir: Path get() = root.resolve("langserver")
    val dotnetDir: Path get() = root.resolve("dotnet")

    fun languageServerDir(version: String): Path = languageServersDir.resolve(version.removePrefix("v"))
    fun languageServerDll(version: String): Path = languageServerDir(version).resolve(BicepReleases.LANGUAGE_SERVER_DLL)
    fun dotnetExecutable(windows: Boolean): Path = dotnetDir.resolve(if (windows) "dotnet.exe" else "dotnet")

    companion object {
        val default: BicepManagedPaths by lazy { BicepManagedPaths(PathManager.getSystemDir().resolve("big-bicep")) }
    }
}
