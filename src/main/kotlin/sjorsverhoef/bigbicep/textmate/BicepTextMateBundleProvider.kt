package sjorsverhoef.bigbicep.textmate

import com.intellij.openapi.diagnostic.logger
import com.intellij.openapi.extensions.PluginAware
import com.intellij.openapi.extensions.PluginDescriptor
import org.jetbrains.plugins.textmate.api.TextMateBundleProvider
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

/**
 * Registers the Bicep TextMate bundle shipped in `<plugin dir>/textmate/bicep`.
 *
 * The bundle is kept outside the jar because [TextMateBundleProvider.PluginBundle] needs a real [Path].
 * The plugin directory comes from the [PluginDescriptor] the platform injects through [PluginAware].
 */
class BicepTextMateBundleProvider : TextMateBundleProvider, PluginAware {
    private var pluginPath: Path? = null

    override fun setPluginDescriptor(pluginDescriptor: PluginDescriptor) {
        pluginPath = pluginDescriptor.pluginPath
    }

    override fun getBundles(): List<TextMateBundleProvider.PluginBundle> {
        val dir = resolveBundleDir() ?: return emptyList()
        return listOf(TextMateBundleProvider.PluginBundle(BUNDLE_NAME, dir))
    }

    private fun resolveBundleDir(): Path? {
        val candidates = buildList {
            // Overridable for tests and for running the grammar straight from the source tree.
            System.getProperty(TEXTMATE_DIR_PROPERTY)?.let { add(Paths.get(it).resolve(BUNDLE_NAME)) }
            // Installed layout: <plugin dir>/textmate/bicep, copied next to lib/ by the prepareSandbox tasks.
            pluginPath?.let { add(it.resolve("textmate").resolve(BUNDLE_NAME)) }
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
