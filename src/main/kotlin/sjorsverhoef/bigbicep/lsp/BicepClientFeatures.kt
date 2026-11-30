package sjorsverhoef.bigbicep.lsp

import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.vfs.VirtualFile
import com.redhat.devtools.lsp4ij.client.features.LSPClientFeatures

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

    companion object {
        const val ENABLED_IN_TESTS_PROPERTY = "bigbicep.lsp.enabledInTests"
    }
}
