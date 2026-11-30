package sjorsverhoef.bigbicep.lang

import com.intellij.lang.Language

/**
 * Marker language for Bicep files. There is no PSI parser: editor features come from the language server (LSP4IJ)
 * and syntax colouring from the TextMate grammar wired to this language in plugin.xml.
 *
 * The ID is prefixed to avoid clashing with JetBrains' own Bicep plugin when both are installed.
 */
object BicepLanguage : Language("BigBicep") {
    private fun readResolve(): Any = BicepLanguage

    override fun getDisplayName(): String = "Bicep"
}
