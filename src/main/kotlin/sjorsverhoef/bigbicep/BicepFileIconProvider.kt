package sjorsverhoef.bigbicep

import com.intellij.ide.FileIconProvider
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import javax.swing.Icon

/**
 * Provides file icons for Bicep files. A dedicated [com.intellij.openapi.fileTypes.FileType] is intentionally
 * not registered: doing so would disable the TextMate-based syntax colouring that this plugin relies on.
 */
class BicepFileIconProvider : FileIconProvider {
    override fun getIcon(file: VirtualFile, flags: Int, project: Project?): Icon? =
        when (BicepFiles.kindOf(file.name)) {
            BicepFiles.Kind.BICEP -> BigBicepIcons.Bicep
            BicepFiles.Kind.BICEP_PARAM -> BigBicepIcons.BicepParam
            null -> null
        }
}

object BicepFiles {
    const val BICEP_EXTENSION = "bicep"
    const val BICEP_PARAM_EXTENSION = "bicepparam"

    /** LSP `languageId` values, matching the VS Code extension. */
    const val BICEP_LANGUAGE_ID = "bicep"
    const val BICEP_PARAM_LANGUAGE_ID = "bicep-params"

    enum class Kind { BICEP, BICEP_PARAM }

    fun kindOf(fileName: String): Kind? = when (fileName.substringAfterLast('.', "").lowercase()) {
        BICEP_EXTENSION -> Kind.BICEP
        BICEP_PARAM_EXTENSION -> Kind.BICEP_PARAM
        else -> null
    }
}
