package sjorsverhoef.bigbicep.actions

import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.project.DumbAware
import com.redhat.devtools.lsp4ij.LanguageServerManager
import com.redhat.devtools.lsp4ij.installation.ServerInstallationContext

const val BICEP_SERVER_ID = "bicep"

abstract class BicepLanguageServerAction : AnAction(), DumbAware {
    override fun getActionUpdateThread(): ActionUpdateThread = ActionUpdateThread.BGT

    override fun update(e: AnActionEvent) {
        e.presentation.isEnabledAndVisible = e.project != null
    }
}

/** Stops and starts the Bicep language server of the current project. */
class RestartBicepLanguageServerAction : BicepLanguageServerAction() {
    override fun actionPerformed(e: AnActionEvent) {
        val project = e.project ?: return
        LanguageServerManager.getInstance(project)
            .start(BICEP_SERVER_ID, LanguageServerManager.StartOptions().setForceStart(true).setForceRestart(true))
    }
}

/** Re-runs the installer (language server download and .NET runtime check) and restarts the server. */
class ReinstallBicepLanguageServerAction : BicepLanguageServerAction() {
    override fun actionPerformed(e: AnActionEvent) {
        val project = e.project ?: return
        LanguageServerManager.getInstance(project)
            .install(BICEP_SERVER_ID, ServerInstallationContext().setForceInstall(true).setStartServerAfterInstallation(true))
    }
}
