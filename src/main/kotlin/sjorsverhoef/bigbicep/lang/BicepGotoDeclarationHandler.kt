package sjorsverhoef.bigbicep.lang

import com.intellij.codeInsight.navigation.CtrlMouseHandler2
import com.intellij.codeInsight.navigation.actions.GotoDeclarationHandler
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.progress.ProcessCanceledException
import com.intellij.psi.PsiElement
import com.redhat.devtools.lsp4ij.features.documentLink.LSPDocumentLinkGotoDeclarationHandler
import com.redhat.devtools.lsp4ij.features.navigation.LSPGotoDeclarationHandler

class BicepGotoDeclarationHandler : GotoDeclarationHandler {
    private val definitions = LSPGotoDeclarationHandler()
    private val links = LSPDocumentLinkGotoDeclarationHandler()

    override fun getGotoDeclarationTargets(sourceElement: PsiElement?, offset: Int, editor: Editor): Array<out PsiElement?>? {
        if (sourceElement?.containingFile !is BicepFile || !isCtrlMouseHover()) return null

        val targets = definitions.getGotoDeclarationTargets(sourceElement, offset, editor)
        if (!targets.isNullOrEmpty()) return targets

        val documentLinks = links.getGotoDeclarationTargets(sourceElement, offset, editor)
        if (documentLinks?.any { it != null } == true) return documentLinks

        // Returning null lets the generic LSP evaluator guess a target from the word, even if it cannot resolve.
        throw ProcessCanceledException()
    }

    // Match LSP4IJ's hover detection for compatibility with IDEs predating CtrlMouseActionElement.
    private fun isCtrlMouseHover(): Boolean = stackWalker.walk { frames ->
        frames.anyMatch { it.className == CtrlMouseHandler2::class.java.name }
    }

    companion object {
        private val stackWalker = StackWalker.getInstance()
    }
}
