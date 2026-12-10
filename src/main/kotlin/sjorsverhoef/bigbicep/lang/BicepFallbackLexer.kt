package sjorsverhoef.bigbicep.lang

import com.intellij.lexer.LexerBase
import com.intellij.psi.TokenType
import com.intellij.psi.tree.IElementType

/** Splits the text into words, so that PSI-based editor features such as the Ctrl/Cmd+hover underline work on one word. */
internal class BicepFallbackLexer : LexerBase() {
    private var buffer: CharSequence = ""
    private var end = 0
    private var start = 0
    private var next = 0
    private var type: IElementType? = null

    override fun start(buffer: CharSequence, startOffset: Int, endOffset: Int, initialState: Int) {
        this.buffer = buffer
        end = endOffset
        start = startOffset
        locateToken()
    }

    override fun advance() {
        start = next
        locateToken()
    }

    private fun locateToken() {
        next = start
        if (start >= end) {
            type = null
            return
        }

        val first = buffer[next++]
        type = when {
            first.isWhitespace() -> {
                while (next < end && buffer[next].isWhitespace()) next++
                TokenType.WHITE_SPACE
            }
            first.isWordCharacter() -> {
                while (next < end && buffer[next].isWordCharacter()) next++
                WORD
            }
            else -> PUNCTUATION
        }
    }

    override fun getState(): Int = 0
    override fun getTokenType(): IElementType? = type
    override fun getTokenStart(): Int = start
    override fun getTokenEnd(): Int = next
    override fun getBufferSequence(): CharSequence = buffer
    override fun getBufferEnd(): Int = end

    private fun Char.isWordCharacter(): Boolean = isLetterOrDigit() || this == '_'

    companion object {
        private val WORD = IElementType("BICEP_WORD", BicepLanguage)
        private val PUNCTUATION = IElementType("BICEP_PUNCTUATION", BicepLanguage)
    }
}
