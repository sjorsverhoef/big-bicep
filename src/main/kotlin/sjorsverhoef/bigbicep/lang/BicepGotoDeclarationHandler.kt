package sjorsverhoef.bigbicep.lang

import com.intellij.codeInsight.navigation.CtrlMouseHandler2
import com.intellij.codeInsight.navigation.actions.GotoDeclarationHandler
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.editor.event.VisibleAreaEvent
import com.intellij.openapi.progress.ProcessCanceledException
import com.intellij.psi.PsiElement
import com.redhat.devtools.lsp4ij.features.LSPPsiElement
import com.redhat.devtools.lsp4ij.features.documentLink.LSPDocumentLinkGotoDeclarationHandler
import com.redhat.devtools.lsp4ij.features.navigation.LSPGotoDeclarationHandler
import sjorsverhoef.bigbicep.lsp.BicepDefinitions
import java.util.concurrent.atomic.AtomicLong

/**
 * Go to declaration for Bicep files, on top of LSP4IJ's:
 * - Ctrl/Cmd+hover underlines the PSI leaf under the pointer as soon as a handler returns a target for it, so a
 *   target is only returned when the language server links that text. On its own LSP4IJ links whatever position the
 *   server answers for, which includes keywords and comments.
 * - On a declared name there is no declaration to go to, so it leads to the usages of the symbol instead.
 */
class BicepGotoDeclarationHandler : GotoDeclarationHandler {
    private val definitions = LSPGotoDeclarationHandler()
    private val links = LSPDocumentLinkGotoDeclarationHandler()
    private val hovers = AtomicLong()

    override fun getGotoDeclarationTargets(sourceElement: PsiElement?, offset: Int, editor: Editor): Array<out PsiElement?>? {
        val file = sourceElement?.containingFile as? BicepFile ?: return null
        val hovering = isCtrlMouseHover()

        val range = sourceElement.textRange
        if (!range.isEmpty) {
            // The platform also asks for an identifier from the position right behind it.
            val position = offset.coerceIn(range.startOffset, range.endOffset - 1)
            // Asked first: it makes sure the server knows the document.
            val targets = definitions.getGotoDeclarationTargets(sourceElement, position, editor)
            val linked = BicepDefinitions.links(file, editor.document, position).filter { it.origin.contains(range) }
            if (linked.any { it.isDeclaration }) {
                val usages = BicepDefinitions.usages(file, editor.document, position)
                if (usages.isNotEmpty()) {
                    // Hovering only has to tell that the name leads somewhere. Several targets would be announced as
                    // "multiple implementations".
                    return if (hovering) arrayOf(LSPPsiElement(file, range)) else usages.toTypedArray()
                }
            } else if (hovering && linked.isNotEmpty() && !targets.isNullOrEmpty()) {
                return targets
            }
        }
        // Everything else that is not hovering is navigated by LSP4IJ's own handlers.
        if (!hovering) return null
        val hover = hovers.incrementAndGet()

        val documentLinks = links.getGotoDeclarationTargets(sourceElement, offset, editor)
        if (documentLinks?.any { it != null } == true) return documentLinks

        // Returning null lets the generic LSP evaluator guess a target from the word, even if it cannot resolve.
        dropUnderline(editor, hover)
        throw ProcessCanceledException()
    }

    /**
     * The platform only replaces the underline of the previously hovered symbol when a hover computes a result, and
     * cancelling is not one. Without this that underline stays while the pointer is over text that links nowhere.
     */
    private fun dropUnderline(editor: Editor, hover: Long) {
        val project = editor.project ?: return
        ApplicationManager.getApplication().invokeLater({
            // A newer hover decides for itself; dropping here would cancel it.
            if (hover == hovers.get() && !editor.isDisposed) {
                val area = editor.scrollingModel.visibleArea
                project.getServiceIfCreated(CtrlMouseHandler2::class.java)?.visibleAreaChanged(VisibleAreaEvent(editor, area, area))
            }
        }, project.disposed)
    }

    // Match LSP4IJ's hover detection for compatibility with IDEs predating CtrlMouseActionElement.
    private fun isCtrlMouseHover(): Boolean = stackWalker.walk { frames ->
        frames.anyMatch { it.className == CtrlMouseHandler2::class.java.name }
    }

    companion object {
        private val stackWalker = StackWalker.getInstance()
    }
}
