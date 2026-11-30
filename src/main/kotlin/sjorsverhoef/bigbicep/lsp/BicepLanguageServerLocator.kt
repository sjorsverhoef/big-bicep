package sjorsverhoef.bigbicep.lsp

import com.intellij.openapi.util.SystemInfo
import com.intellij.util.EnvironmentUtil
import sjorsverhoef.bigbicep.settings.BigBicepSettings
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

/**
 * Resolves the command used to launch Bicep.LangServer.
 *
 * Lookup order for the `dotnet` host: settings override, `DOTNET_ROOT`, `PATH`, well-known install locations.
 * The language server itself currently only comes from the settings (automatic download is a Phase 1 feature).
 */
object BicepLanguageServerLocator {

    fun resolveCommand(settings: BigBicepSettings): List<String>? {
        val serverDll = resolveLanguageServer(settings) ?: return null
        val dotnet = resolveDotnet(settings) ?: return null
        return listOf(dotnet.toString(), serverDll.toString(), "--stdio")
    }

    fun resolveLanguageServer(settings: BigBicepSettings): Path? =
        settings.languageServerPath.takeIf { it.isNotBlank() }?.let(Paths::get)?.takeIf(Files::isRegularFile)

    fun resolveDotnet(settings: BigBicepSettings, env: Map<String, String> = EnvironmentUtil.getEnvironmentMap()): Path? {
        settings.dotnetPath.takeIf { it.isNotBlank() }?.let(Paths::get)?.takeIf(::isExecutable)?.let { return it }

        val exe = if (SystemInfo.isWindows) "dotnet.exe" else "dotnet"
        val candidates = buildList {
            env["DOTNET_ROOT"]?.let { add(Paths.get(it, exe)) }
            env["PATH"]?.split(java.io.File.pathSeparator)?.forEach { add(Paths.get(it, exe)) }
            val home = System.getProperty("user.home")
            when {
                SystemInfo.isWindows -> {
                    env["ProgramFiles"]?.let { add(Paths.get(it, "dotnet", exe)) }
                    add(Paths.get(home, ".dotnet", exe))
                }
                SystemInfo.isMac -> {
                    add(Paths.get("/usr/local/share/dotnet", exe))
                    add(Paths.get("/opt/homebrew/bin", exe))
                    add(Paths.get(home, ".dotnet", exe))
                }
                else -> {
                    add(Paths.get("/usr/share/dotnet", exe))
                    add(Paths.get("/usr/lib/dotnet", exe))
                    add(Paths.get("/usr/bin", exe))
                    add(Paths.get(home, ".dotnet", exe))
                }
            }
        }
        return candidates.firstOrNull(::isExecutable)
    }

    private fun isExecutable(path: Path): Boolean = Files.isRegularFile(path) && Files.isExecutable(path)
}
