package sjorsverhoef.bigbicep.lsp

import com.intellij.execution.configurations.GeneralCommandLine
import com.intellij.notification.Notification
import com.intellij.notification.NotificationAction
import com.intellij.notification.NotificationGroupManager
import com.intellij.notification.NotificationType
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.options.ShowSettingsUtil
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import com.redhat.devtools.lsp4ij.server.CannotStartProcessException
import com.redhat.devtools.lsp4ij.server.OSProcessStreamConnectionProvider
import sjorsverhoef.bigbicep.BigBicepBundle
import sjorsverhoef.bigbicep.settings.BigBicepConfigurable
import sjorsverhoef.bigbicep.settings.BigBicepSettings
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

/**
 * Starts `dotnet Bicep.LangServer.dll --stdio`.
 *
 * By the time LSP4IJ calls [start], [sjorsverhoef.bigbicep.lsp.install.BicepServerInstaller] has already
 * downloaded anything that was missing, so an unresolved toolchain here means a misconfiguration.
 */
class BicepStreamConnectionProvider(
    private val project: Project,
    private val resolver: BicepToolchainResolver = BicepToolchainResolver(),
) : OSProcessStreamConnectionProvider() {

    override fun start() {
        val message = when (val resolution = resolver.resolve(BigBicepSettings.getInstance())) {
            is BicepToolchainResolution.Ready -> {
                commandLine = GeneralCommandLine(resolution.toolchain.command)
                    .withWorkDirectory(workingDirectory(resolution.toolchain).toString())
                    .withEnvironment("DOTNET_CLI_TELEMETRY_OPTOUT", "1")
                    .withEnvironment("DOTNET_NOLOGO", "1")
                super.start()
                return
            }
            is BicepToolchainResolution.InvalidSettings -> resolution.message
            is BicepToolchainResolution.LanguageServerMissing -> BigBicepBundle.message("lsp.notConfigured.message")
            is BicepToolchainResolution.DotnetMissing -> BigBicepBundle.message("lsp.install.dotnetMissing", resolution.requiredMajorVersion)
        }
        notify(message)
        throw CannotStartProcessException(message)
    }

    override fun getInitializationOptions(rootUri: VirtualFile?): Any = mapOf("enableRegistryContent" to true)

    /** The project directory when it exists (LightEdit/default projects may have none), else the server's own directory. */
    private fun workingDirectory(toolchain: BicepToolchain): Path =
        project.basePath?.let(Paths::get)?.takeIf(Files::isDirectory) ?: toolchain.languageServerDll.parent

    private fun notify(message: String) {
        NotificationGroupManager.getInstance()
            .getNotificationGroup(NOTIFICATION_GROUP)
            .createNotification(BigBicepBundle.message("lsp.notConfigured.title"), message, NotificationType.WARNING)
            .addAction(object : NotificationAction(BigBicepBundle.message("settings.display.name")) {
                override fun actionPerformed(e: AnActionEvent, notification: Notification) {
                    ShowSettingsUtil.getInstance().showSettingsDialog(project, BigBicepConfigurable::class.java)
                    notification.expire()
                }
            })
            .notify(project)
    }

    companion object {
        const val NOTIFICATION_GROUP = "Big Bicep"
    }
}
