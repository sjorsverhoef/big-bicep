package sjorsverhoef.bigbicep.lsp

import com.intellij.openapi.editor.Document
import com.intellij.openapi.progress.ProcessCanceledException
import com.intellij.openapi.progress.ProgressManager
import com.intellij.openapi.util.TextRange
import com.intellij.openapi.util.text.StringUtil
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.PsiDocumentManager
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.PsiManager
import com.redhat.devtools.lsp4ij.LSPIJUtils
import com.redhat.devtools.lsp4ij.LanguageServerItem
import com.redhat.devtools.lsp4ij.LanguageServerManager
import com.redhat.devtools.lsp4ij.client.features.FileUriSupport
import com.redhat.devtools.lsp4ij.features.LSPPsiElement
import org.eclipse.lsp4j.DefinitionParams
import org.eclipse.lsp4j.ReferenceContext
import org.eclipse.lsp4j.ReferenceParams
import org.eclipse.lsp4j.TextDocumentIdentifier
import sjorsverhoef.bigbicep.actions.BICEP_SERVER_ID
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

/**
 * What LSP4IJ's navigation leaves out of the language server's answers: where a definition originates from, and
 * the usages of a declaration.
 *
 * The Bicep language server resolves nearly every position inside a declaration to the declared symbol: the `param`
 * keyword, a comment between the decorators and the declared name all yield the same definition. Only
 * `originSelectionRange` tells which text an answer belongs to.
 */
internal object BicepDefinitions {

    /** A definition: the text it originates from and, when that is in the same file, the declared name it leads to. */
    class Link(val origin: TextRange, private val declaration: TextRange?) {
        /** Whether the definition originates from the declared name itself, which leaves nowhere to navigate to. */
        val isDeclaration: Boolean get() = origin == declaration
    }

    /** The definitions the server finds at [offset]. */
    fun links(file: PsiFile, document: Document, offset: Int): List<Link> {
        val virtualFile = file.virtualFile ?: return emptyList()
        val links = request(file) { server, uri ->
            server.textDocumentService.definition(DefinitionParams(uri, LSPIJUtils.toPosition(offset, document)))
        }
        val (server, answer) = links ?: return emptyList()
        return answer.takeIf { it.isRight }?.right.orEmpty().mapNotNull { link ->
            val origin = link.originSelectionRange?.let { LSPIJUtils.toTextRange(it, document) } ?: return@mapNotNull null
            val sameFile = FileUriSupport.findFileByUri(link.targetUri, server.clientFeatures) == virtualFile
            val declaration = (link.targetSelectionRange ?: link.targetRange)?.takeIf { sameFile }
            Link(origin, declaration?.let { LSPIJUtils.toTextRange(it, document) })
        }
    }

    /** The places where the symbol declared at [offset] is used. */
    fun usages(file: PsiFile, document: Document, offset: Int): List<PsiElement> {
        val references = request(file) { server, uri ->
            val params = ReferenceParams(uri, LSPIJUtils.toPosition(offset, document), ReferenceContext(false))
            server.textDocumentService.references(params)
        }
        val (server, locations) = references ?: return emptyList()
        return locations.orEmpty().mapNotNull { location ->
            val usageFile = FileUriSupport.findFileByUri(location?.uri ?: return@mapNotNull null, server.clientFeatures)
            usage(usageFile ?: return@mapNotNull null, file, location)
        }
    }

    private fun usage(usageFile: VirtualFile, origin: PsiFile, location: org.eclipse.lsp4j.Location): PsiElement? {
        val psiFile = PsiManager.getInstance(origin.project).findFile(usageFile) ?: return null
        val document = PsiDocumentManager.getInstance(origin.project).getDocument(psiFile) ?: return null
        val range = LSPIJUtils.toTextRange(location.range, document) ?: return null
        return BicepUsage(psiFile, range, document)
    }

    private fun <T> request(
        file: PsiFile,
        send: (LanguageServerItem, TextDocumentIdentifier) -> CompletableFuture<T>,
    ): Pair<LanguageServerItem, T>? {
        val virtualFile = file.virtualFile ?: return null
        val server = await(LanguageServerManager.getInstance(file.project).getLanguageServer(BICEP_SERVER_ID, virtualFile))
            ?: return null
        val request = send(server, TextDocumentIdentifier(FileUriSupport.toString(virtualFile, server.clientFeatures)))
        try {
            return await(request)?.let { server to it }
        } finally {
            if (!request.isDone) request.cancel(true)
        }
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

/**
 * A usage as the platform lists it when there are several to choose from: its line of code and position. LSP4IJ's
 * element shows the name of the symbol, which is the same for every usage.
 */
private class BicepUsage(file: PsiFile, range: TextRange, document: Document) : LSPPsiElement(file, range) {
    private val line = document.getLineNumber(range.startOffset)
    private val code = StringUtil.first(
        document.getText(TextRange(document.getLineStartOffset(line), document.getLineEndOffset(line))).trim(), 120, true,
    )

    override fun getPresentableText(): String = code
    override fun getLocationString(): String = "${containingFile.name}:${line + 1}"
}
