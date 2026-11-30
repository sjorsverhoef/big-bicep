package sjorsverhoef.bigbicep.lsp.install

import com.intellij.execution.ui.ConsoleViewContentType
import com.intellij.openapi.diagnostic.logger
import com.intellij.openapi.progress.ProgressIndicator
import com.redhat.devtools.lsp4ij.installation.LanguageServerInstallerBase
import sjorsverhoef.bigbicep.BigBicepBundle
import sjorsverhoef.bigbicep.lsp.BicepManagedPaths
import sjorsverhoef.bigbicep.lsp.BicepToolchainResolution
import sjorsverhoef.bigbicep.lsp.BicepToolchainResolver
import sjorsverhoef.bigbicep.lsp.DotnetRuntimes
import sjorsverhoef.bigbicep.settings.BigBicepSettings
import java.io.IOException

/**
 * LSP4IJ runs this before every language server start: [checkServerInstalled] is cheap and succeeds when both a
 * `dotnet` host with the right runtime and `Bicep.LangServer.dll` are available; otherwise [install] downloads
 * whatever is missing (language server first, then a private .NET runtime if the user allows it).
 */
class BicepServerInstaller(
    private val managedPaths: BicepManagedPaths = BicepManagedPaths.default,
    private val resolver: BicepToolchainResolver = BicepToolchainResolver(managedPaths),
) : LanguageServerInstallerBase() {

    override fun getInstallationTaskTitle(): String = BigBicepBundle.message("lsp.install.title")

    override fun checkServerInstalled(indicator: ProgressIndicator): Boolean {
        DotnetRuntimes.invalidate()
        return when (val resolution = resolver.resolve(BigBicepSettings.getInstance())) {
            is BicepToolchainResolution.Ready -> {
                print(BigBicepBundle.message("lsp.install.using", resolution.toolchain.dotnet, resolution.toolchain.languageServerDll))
                true
            }
            is BicepToolchainResolution.InvalidSettings -> throw IOException(resolution.message)
            is BicepToolchainResolution.LanguageServerMissing -> false
            is BicepToolchainResolution.DotnetMissing -> false
        }
    }

    override fun install(indicator: ProgressIndicator) {
        val settings = BigBicepSettings.getInstance()
        var resolution = resolver.resolve(settings)

        if (resolution is BicepToolchainResolution.LanguageServerMissing) {
            val version = resolution.version
            print(BigBicepBundle.message("lsp.install.downloadingServer", version))
            val dll = BicepLanguageServerDownloader(managedPaths).install(version, indicator)
            print(BigBicepBundle.message("lsp.install.installedServer", dll))
            resolution = resolver.resolve(settings)
        }

        if (resolution is BicepToolchainResolution.DotnetMissing) {
            val major = resolution.requiredMajorVersion
            if (!settings.autoInstallDotnet) {
                throw IOException(BigBicepBundle.message("lsp.install.dotnetMissing", major))
            }
            print(BigBicepBundle.message("lsp.install.installingDotnet", major, managedPaths.dotnetDir))
            val dotnet = DotnetInstaller(managedPaths, log = ::print).install(major, indicator)
            print(BigBicepBundle.message("lsp.install.installedDotnet", dotnet))
            resolution = resolver.resolve(settings)
        }

        when (resolution) {
            is BicepToolchainResolution.Ready -> Unit
            is BicepToolchainResolution.InvalidSettings -> throw IOException(resolution.message)
            is BicepToolchainResolution.LanguageServerMissing ->
                throw IOException("Bicep language server ${resolution.version} is still missing after installation")
            is BicepToolchainResolution.DotnetMissing ->
                throw IOException(BigBicepBundle.message("lsp.install.dotnetMissing", resolution.requiredMajorVersion))
        }
    }

    private fun print(message: String) {
        LOG.info(message)
        consoleProviders.forEach { it.print(message + "\n", ConsoleViewContentType.LOG_INFO_OUTPUT) }
    }

    companion object {
        private val LOG = logger<BicepServerInstaller>()
    }
}
