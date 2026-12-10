package sjorsverhoef.bigbicep.lsp

import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.vfs.VirtualFile
import com.redhat.devtools.lsp4ij.client.features.LSPClientFeatures
import org.eclipse.lsp4j.InitializeParams

class BicepClientFeatures : LSPClientFeatures() {

    /**
     * Opening a `.bicep` file in a unit test must not spawn (or download) the real language server; integration
     * tests that want it set [ENABLED_IN_TESTS_PROPERTY].
     */
    override fun isEnabled(file: VirtualFile): Boolean {
        if (ApplicationManager.getApplication().isUnitTestMode && System.getProperty(ENABLED_IN_TESTS_PROPERTY) != "true") {
            return false
        }
        return super.isEnabled(file)
    }

    /**
     * With dynamic registration the server announces semantic tokens only some time after it has started. A file that
     * is already open by then, such as one restored at IDE startup, has asked for its tokens before that, and LSP4IJ
     * keeps the "not supported" answer until the file is edited. Without it they are part of the `initialize` response.
     */
    override fun initializeParams(initializeParams: InitializeParams) {
        super.initializeParams(initializeParams)
        initializeParams.capabilities?.textDocument?.semanticTokens?.dynamicRegistration = false
    }

    companion object {
        const val ENABLED_IN_TESTS_PROPERTY = "bigbicep.lsp.enabledInTests"
    }
}
