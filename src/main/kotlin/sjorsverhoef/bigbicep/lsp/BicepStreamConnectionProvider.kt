package sjorsverhoef.bigbicep.lsp

import com.intellij.execution.configurations.GeneralCommandLine
import com.intellij.notification.NotificationGroupManager
import com.intellij.notification.NotificationType
import com.intellij.openapi.options.ShowSettingsUtil
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import com.redhat.devtools.lsp4ij.server.CannotStartProcessException
import com.redhat.devtools.lsp4ij.server.OSProcessStreamConnectionProvider
import sjorsverhoef.bigbicep.BigBicepBundle
import sjorsverhoef.bigbicep.settings.BigBicepConfigurable
import sjorsverhoef.bigbicep.settings.BigBicepSettings

/**
 * Starts `dotnet Bicep.LangServer.dll --stdio`.
 *
 * Phase 0: the server and dotnet locations come from the settings only. Automatic download of the language
 * server and detection/installation of the .NET runtime follow in Phase 1.
 */
class BicepStreamConnectionProvider(private val project: Project) : OSProcessStreamConnectionProvider() {

    override fun start() {
        val command = BicepLanguageServerLocator.resolveCommand(BigBicepSettings.getInstance())
            ?: run {
                notifyNotConfigured()
                throw CannotStartProcessException(BigBicepBundle.message("lsp.notConfigured.message"))
            }
        commandLine = GeneralCommandLine(command).withWorkDirectory(project.basePath)
        super.start()
    }

    override fun getInitializationOptions(rootUri: VirtualFile?): Any = mapOf("enableRegistryContent" to true)

    private fun notifyNotConfigured() {
        NotificationGroupManager.getInstance()
            .getNotificationGroup(NOTIFICATION_GROUP)
            .createNotification(
                BigBicepBundle.message("lsp.notConfigured.title"),
                BigBicepBundle.message("lsp.notConfigured.message"),
                NotificationType.WARNING,
            )
            .addAction(object : com.intellij.notification.NotificationAction(BigBicepBundle.message("settings.display.name")) {
                override fun actionPerformed(e: com.intellij.openapi.actionSystem.AnActionEvent, notification: com.intellij.notification.Notification) {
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
