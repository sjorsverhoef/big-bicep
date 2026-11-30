package sjorsverhoef.bigbicep.lsp

import com.intellij.openapi.project.Project
import com.redhat.devtools.lsp4ij.client.LanguageClientImpl
import org.eclipse.lsp4j.jsonrpc.services.JsonNotification

/**
 * Language client for Bicep.LangServer. Handles the custom notifications the server sends in addition to
 * the standard LSP ones (see `src/vscode-bicep/src/infrastructure/language-client` in Azure/bicep).
 */
class BicepLanguageClient(project: Project) : LanguageClientImpl(project) {

    /**
     * Sent by the server when it wants the editor to re-trigger completion (e.g. after inserting a snippet).
     * Accepted and ignored for now so the server does not log "unhandled notification" errors.
     */
    @JsonNotification("bicep/triggerEditorCompletion")
    fun triggerEditorCompletion() {
    }
}
