package sjorsverhoef.bigbicep.textmate

import com.intellij.openapi.application.PathManager
import com.intellij.openapi.diagnostic.logger
import org.jetbrains.plugins.textmate.api.TextMateBundleProvider
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

/**
 * Registers the official Bicep TextMate grammar (https://github.com/Azure/bicep, MIT) with the platform's
 * TextMate plugin. The bundle is shipped as plain files under `<plugin dir>/textmate/bicep` because the
 * TextMate plugin needs a real filesystem [Path].
 */
class BicepTextMateBundleProvider : TextMateBundleProvider {
    override fun getBundles(): List<TextMateBundleProvider.PluginBundle> {
        val dir = resolveBundleDir() ?: return emptyList()
        return listOf(TextMateBundleProvider.PluginBundle(BUNDLE_NAME, dir))
    }

    private fun resolveBundleDir(): Path? {
        val candidates = buildList {
            // Overridable for tests and for running the grammar straight from the source tree.
            System.getProperty(TEXTMATE_DIR_PROPERTY)?.let { add(Paths.get(it).resolve(BUNDLE_NAME)) }
            // Installed layout: <plugin dir>/lib/big-bicep.jar -> <plugin dir>/textmate/bicep (copied by prepareSandbox).
            PathManager.getJarForClass(javaClass)?.parent?.parent?.let { add(it.resolve("textmate").resolve(BUNDLE_NAME)) }
        }
        val dir = candidates.firstOrNull { Files.isRegularFile(it.resolve("package.json")) }
        if (dir == null) {
            LOG.warn("Bicep TextMate bundle not found; looked in $candidates")
        }
        return dir
    }

    companion object {
        const val BUNDLE_NAME = "bicep"
        const val TEXTMATE_DIR_PROPERTY = "bigbicep.textmate.dir"
        private val LOG = logger<BicepTextMateBundleProvider>()
    }
}
