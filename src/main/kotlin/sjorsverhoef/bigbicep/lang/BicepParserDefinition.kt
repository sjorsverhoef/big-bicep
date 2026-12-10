package sjorsverhoef.bigbicep.lang

import com.intellij.extapi.psi.ASTWrapperPsiElement
import com.intellij.extapi.psi.PsiFileBase
import com.intellij.lang.ASTNode
import com.intellij.lang.ParserDefinition
import com.intellij.lang.PsiParser
import com.intellij.lexer.Lexer
import com.intellij.openapi.fileTypes.FileType
import com.intellij.openapi.project.Project
import com.intellij.psi.FileViewProvider
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.tree.IFileElementType
import com.intellij.psi.tree.TokenSet

/**
 * Minimal PSI: a flat list of words, punctuation and whitespace. Everything semantic comes from the language server.
 *
 * LSP4IJ's semantic-token PSI is deliberately not used on top of it. It is one element spanning the file whenever the
 * tokens are not loaded (until the server has answered, and again after every edit), which made Ctrl/Cmd+hover
 * underline the whole file and Ctrl/Cmd+click jump to its start.
 *
 * Without a parser definition the PSI file would belong to `PlainTextLanguage`, and language-keyed
 * extensions (commenter, LSP4IJ language features, ...) registered for [BicepLanguage] would never apply.
 */
class BicepParserDefinition : ParserDefinition {
    override fun createLexer(project: Project?): Lexer = BicepFallbackLexer()

    override fun createParser(project: Project?): PsiParser = PsiParser { root, builder ->
        val mark = builder.mark()
        while (!builder.eof()) builder.advanceLexer()
        mark.done(root)
        builder.treeBuilt
    }

    override fun getFileNodeType(): IFileElementType = FILE
    override fun getCommentTokens(): TokenSet = TokenSet.EMPTY
    override fun getStringLiteralElements(): TokenSet = TokenSet.EMPTY
    override fun createElement(node: ASTNode): PsiElement = ASTWrapperPsiElement(node)
    override fun createFile(viewProvider: FileViewProvider): PsiFile = BicepFile(viewProvider)

    companion object {
        val FILE = IFileElementType(BicepLanguage)
    }
}

class BicepFile(viewProvider: FileViewProvider) : PsiFileBase(viewProvider, BicepLanguage) {
    /** Either [BicepFileType] or [BicepParamFileType], depending on the extension. */
    override fun getFileType(): FileType = viewProvider.fileType
    override fun toString(): String = "Bicep file: $name"
}
