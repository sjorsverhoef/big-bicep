package sjorsverhoef.bigbicep.lsp

import com.intellij.openapi.project.Project
import com.redhat.devtools.lsp4ij.LanguageServerFactory
import com.redhat.devtools.lsp4ij.client.LanguageClientImpl
import com.redhat.devtools.lsp4ij.server.StreamConnectionProvider

class BicepLanguageServerFactory : LanguageServerFactory {
    override fun createConnectionProvider(project: Project): StreamConnectionProvider =
        BicepStreamConnectionProvider(project)

    override fun createLanguageClient(project: Project): LanguageClientImpl = BicepLanguageClient(project)
}
