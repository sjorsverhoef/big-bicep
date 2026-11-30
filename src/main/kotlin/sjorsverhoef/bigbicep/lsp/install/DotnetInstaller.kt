package sjorsverhoef.bigbicep.lsp.install

import com.intellij.execution.configurations.GeneralCommandLine
import com.intellij.execution.process.CapturingProcessAdapter
import com.intellij.execution.process.OSProcessHandler
import com.intellij.execution.process.ProcessEvent
import com.intellij.execution.process.ProcessOutputType
import com.intellij.openapi.diagnostic.logger
import com.intellij.openapi.progress.ProgressIndicator
import com.intellij.openapi.util.Key
import com.intellij.openapi.util.SystemInfo
import com.redhat.devtools.lsp4ij.installation.download.DownloadUtils
import sjorsverhoef.bigbicep.lsp.BicepManagedPaths
import sjorsverhoef.bigbicep.lsp.BicepReleases
import sjorsverhoef.bigbicep.lsp.DotnetRuntimes
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path

/**
 * Installs a private .NET runtime into `<managed root>/dotnet` using Microsoft's official
 * [dotnet-install scripts](https://learn.microsoft.com/dotnet/core/tools/dotnet-install-script).
 *
 * Only the `Microsoft.NETCore.App` runtime (no SDK) of the requested major version is installed, and `--no-path`
 * keeps the installation out of the user's environment.
 */
class DotnetInstaller(
    private val managedPaths: BicepManagedPaths,
    private val windows: Boolean = SystemInfo.isWindows,
    private val download: (url: String, target: Path, indicator: ProgressIndicator) -> Unit = DownloadUtils::download,
    private val log: (String) -> Unit = {},
) {

    fun install(majorVersion: Int, indicator: ProgressIndicator): Path {
        val installDir = managedPaths.dotnetDir
        Files.createDirectories(installDir)
        val script = Files.createTempFile("dotnet-install-", if (windows) ".ps1" else ".sh")
        try {
            val url = BicepReleases.dotnetInstallScriptUrl(windows)
            indicator.text = "Downloading dotnet-install script"
            download(url, script, indicator)

            indicator.text = "Installing .NET $majorVersion runtime into $installDir"
            indicator.isIndeterminate = true
            val commandLine = installCommand(script, installDir, "$majorVersion.0")
            log("$ ${commandLine.commandLineString}")
            run(commandLine, indicator)
        } finally {
            Files.deleteIfExists(script)
        }

        DotnetRuntimes.invalidate()
        val dotnet = managedPaths.dotnetExecutable(windows)
        if (!Files.isRegularFile(dotnet)) throw IOException("dotnet-install finished but $dotnet does not exist")
        if (!DotnetRuntimes.hasNetCoreApp(dotnet, majorVersion)) {
            throw IOException("dotnet-install finished but $dotnet has no ${DotnetRuntimes.NETCORE_APP} $majorVersion runtime")
        }
        return dotnet
    }

    fun installCommand(script: Path, installDir: Path, channel: String): GeneralCommandLine =
        if (windows) {
            GeneralCommandLine(
                "powershell.exe", "-NoProfile", "-NonInteractive", "-ExecutionPolicy", "Bypass",
                "-File", script.toString(),
                "-Runtime", "dotnet", "-Channel", channel, "-InstallDir", installDir.toString(), "-NoPath",
            )
        } else {
            GeneralCommandLine(
                "bash", script.toString(),
                "--runtime", "dotnet", "--channel", channel, "--install-dir", installDir.toString(), "--no-path",
            )
        }

    private fun run(commandLine: GeneralCommandLine, indicator: ProgressIndicator) {
        val handler = OSProcessHandler(commandLine)
        val output = CapturingProcessAdapter()
        handler.addProcessListener(output)
        handler.addProcessListener(object : CapturingProcessAdapter() {
            override fun onTextAvailable(event: ProcessEvent, outputType: Key<*>) {
                val line = event.text.trimEnd()
                if (line.isEmpty()) return
                log(line)
                if (outputType == ProcessOutputType.STDOUT) indicator.text2 = line
            }
        })
        handler.startNotify()
        while (!handler.waitFor(200)) {
            if (indicator.isCanceled) {
                handler.destroyProcess()
                throw com.intellij.openapi.progress.ProcessCanceledException()
            }
        }
        val exitCode = handler.exitCode ?: -1
        if (exitCode != 0) {
            LOG.warn("dotnet-install failed ($exitCode): ${output.output.stderr}")
            throw IOException("dotnet-install exited with code $exitCode: ${output.output.stderr.trim().ifEmpty { output.output.stdout.trim() }}")
        }
    }

    companion object {
        private val LOG = logger<DotnetInstaller>()
    }
}
