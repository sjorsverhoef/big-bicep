package sjorsverhoef.bigbicep.lsp

import com.intellij.openapi.editor.Document
import com.intellij.openapi.progress.ProcessCanceledException
import com.intellij.openapi.progress.ProgressManager
import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiFile
import com.redhat.devtools.lsp4ij.LSPIJUtils
import com.redhat.devtools.lsp4ij.LanguageServerManager
import com.redhat.devtools.lsp4ij.client.features.FileUriSupport
import org.eclipse.lsp4j.DefinitionParams
import org.eclipse.lsp4j.TextDocumentIdentifier
import sjorsverhoef.bigbicep.actions.BICEP_SERVER_ID
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

/**
 * The part of a `textDocument/definition` answer that LSP4IJ's navigation drops: the origin range.
 *
 * The Bicep language server resolves nearly every position inside a declaration to the declared symbol: the `param`
 * keyword, a comment between the decorators and the declared name all yield the same definition. Only
 * `originSelectionRange` tells which text an answer belongs to.
 */
internal object BicepDefinitions {

    /** The text ranges the server names as the origin of the definitions it finds at [offset]. */
    fun origins(file: PsiFile, document: Document, offset: Int): List<TextRange> {
        val virtualFile = file.virtualFile ?: return emptyList()
        val server = await(LanguageServerManager.getInstance(file.project).getLanguageServer(BICEP_SERVER_ID, virtualFile))
            ?: return emptyList()
        val params = DefinitionParams(
            TextDocumentIdentifier(FileUriSupport.toString(virtualFile, server.clientFeatures)),
            LSPIJUtils.toPosition(offset, document),
        )
        val request = server.textDocumentService.definition(params)
        val links = try {
            await(request)?.takeIf { it.isRight }?.right.orEmpty()
        } finally {
            if (!request.isDone) request.cancel(true)
        }
        return links.mapNotNull { link -> link.originSelectionRange?.let { LSPIJUtils.toTextRange(it, document) } }
    }

    /** Waits inside the caller's read action, giving up as soon as that is cancelled. */
    private fun <T> await(future: CompletableFuture<T>): T? {
        try {
            while (true) {
                ProgressManager.checkCanceled()
                try {
                    return future.get(10, TimeUnit.MILLISECONDS)
                } catch (_: TimeoutException) {
                }
            }
        } catch (_: ExecutionException) {
            return null
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
            throw ProcessCanceledException(e)
        }
    }
}
