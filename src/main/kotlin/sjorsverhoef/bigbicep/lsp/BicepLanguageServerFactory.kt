package sjorsverhoef.bigbicep.lsp

import com.intellij.openapi.project.Project
import com.redhat.devtools.lsp4ij.LanguageServerFactory
import com.redhat.devtools.lsp4ij.client.LanguageClientImpl
import com.redhat.devtools.lsp4ij.client.features.LSPClientFeatures
import com.redhat.devtools.lsp4ij.installation.ServerInstaller
import com.redhat.devtools.lsp4ij.server.StreamConnectionProvider
import sjorsverhoef.bigbicep.lsp.install.BicepServerInstaller

class BicepLanguageServerFactory : LanguageServerFactory {
    override fun createConnectionProvider(project: Project): StreamConnectionProvider =
        BicepStreamConnectionProvider(project)

    override fun createLanguageClient(project: Project): LanguageClientImpl = BicepLanguageClient(project)

    override fun createClientFeatures(): LSPClientFeatures = BicepClientFeatures()

    override fun createServerInstaller(): ServerInstaller = BicepServerInstaller()
}
