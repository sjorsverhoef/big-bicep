package sjorsverhoef.bigbicep.lang

import com.intellij.openapi.fileTypes.LanguageFileType
import sjorsverhoef.bigbicep.BigBicepBundle
import sjorsverhoef.bigbicep.BigBicepIcons
import javax.swing.Icon

/**
 * Real (non plain-text-like) file types for `*.bicep` and `*.bicepparam`.
 *
 * Registering them instead of relying on TextMate's generic file type stops the IDE's plugin advertiser from
 * suggesting other Bicep plugins for every opened file, while the TextMate highlighter registered for
 * [BicepLanguage] keeps the grammar-based colouring.
 */
object BicepFileType : LanguageFileType(BicepLanguage) {
    const val EXTENSION = "bicep"

    /** LSP `languageId`, matching the VS Code extension. */
    const val LANGUAGE_ID = "bicep"

    override fun getName(): String = "Bicep"
    override fun getDisplayName(): String = "Bicep"
    override fun getDescription(): String = BigBicepBundle.message("filetype.bicep.description")
    override fun getDefaultExtension(): String = EXTENSION
    override fun getIcon(): Icon = BigBicepIcons.Bicep
}

object BicepParamFileType : LanguageFileType(BicepLanguage, true) {
    const val EXTENSION = "bicepparam"

    /** LSP `languageId`, matching the VS Code extension. */
    const val LANGUAGE_ID = "bicep-params"

    override fun getName(): String = "Bicep Parameters"
    override fun getDisplayName(): String = "Bicep Parameters"
    override fun getDescription(): String = BigBicepBundle.message("filetype.bicepparam.description")
    override fun getDefaultExtension(): String = EXTENSION
    override fun getIcon(): Icon = BigBicepIcons.BicepParam
}
